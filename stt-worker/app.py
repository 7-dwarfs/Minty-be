"""Minty STT 워커.

Spring이 녹음 파일을 보내면 작업 번호(jobId)를 바로 돌려주고, 변환은 뒤에서 하나씩 합니다.
API의 약속(필드 이름, 상태, 오류)은 API.md가 기준입니다. 응답 모델을 바꾸면 API.md도 같은 PR에서 바꿉니다.

실행: run.ps1 (직접 실행하면 uvicorn app:app --port 9000)
환경 변수: STT_MODEL(기본 turbo), STT_DEVICE(cuda | cpu), STT_COMPUTE(cuda면 float16, cpu면 int8)

POST /transcriptions          → 202, {"jobId": "...", "status": "queued"}, Location 헤더
GET  /transcriptions/{jobId}  → 200, {"jobId", "status", "segments", "error"} / 모르는 jobId면 404
GET  /health                  → {"ok": true, "model": "turbo", "device": "cuda", "compute": "float16"}

구조: 요청을 받는 쪽(엔드포인트)은 파일을 저장하고 큐에 넣기만 합니다.
변환은 lifespan에서 시작한 스레드 하나가 큐에서 하나씩 꺼내 합니다. GPU가 한 대라 동시에 하나만 변환합니다.
"""
import logging
import os
import queue
import shutil
import tempfile
import threading
import time
import uuid
from contextlib import asynccontextmanager
from dataclasses import dataclass
from pathlib import Path
from typing import Literal, Optional

from fastapi import FastAPI, File, HTTPException, Response, UploadFile, status
from faster_whisper import WhisperModel
from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel

MODEL = os.getenv("STT_MODEL", "turbo")
DEVICE = os.getenv("STT_DEVICE", "cuda")
COMPUTE = os.getenv("STT_COMPUTE", "float16" if DEVICE == "cuda" else "int8")

# 받은 녹음 파일을 변환이 끝날 때까지 두는 곳. 레포 밖(OS 임시 폴더)이라 .gitignore를 고치지 않아도 됩니다.
JOBS_DIR = Path(tempfile.gettempdir()) / "minty-stt-jobs"

# uvicorn이 이미 화면에 출력하도록 설정해 둔 로거를 같이 씁니다(따로 만들면 INFO가 안 보임).
log = logging.getLogger("uvicorn.error")


# ---------------------------------------------------------------------------
# 응답 모델: JSON 모양을 정하는 곳. 필드 이름은 API.md와 같아야 합니다.
# Python에서는 job_id로 쓰고, JSON으로 나갈 때는 alias(jobId)로 바뀝니다.
# ---------------------------------------------------------------------------

JobStatus = Literal["queued", "processing", "done", "failed"]


class CamelModel(BaseModel):
    # alias_generator: 필드마다 camelCase 별명을 붙임 (job_id → jobId)
    # validate_by_name: 코드에서 JobResponse(job_id=...)처럼 Python 이름으로도 만들 수 있게 함
    #                   (없으면 별명 jobId=... 로만 만들 수 있음)
    model_config = ConfigDict(alias_generator=to_camel, validate_by_name=True)


class Segment(CamelModel):
    start: float
    end: float
    text: str


class SubmitResponse(CamelModel):
    job_id: str
    status: JobStatus


class JobResponse(CamelModel):
    job_id: str
    status: JobStatus
    segments: Optional[list[Segment]] = None
    error: Optional[str] = None


# ---------------------------------------------------------------------------
# 작업 저장소: 메모리에만 둡니다. 워커를 다시 켜면 사라지고, 그때 GET은 404가 됩니다(API.md "상태의 뜻").
# jobs는 엔드포인트 스레드들과 변환 스레드가 같이 만지므로 항상 jobs_lock 안에서 읽고 씁니다.
# ---------------------------------------------------------------------------

@dataclass
class Job:
    id: str
    path: Path
    status: JobStatus = "queued"
    segments: Optional[list[Segment]] = None
    error: Optional[str] = None


jobs: dict[str, Job] = {}
jobs_lock = threading.Lock()
# 큐에는 jobId만 넣습니다. None은 "이제 그만"이라는 종료 신호입니다.
job_queue: "queue.Queue[Optional[str]]" = queue.Queue()

state = {}


def run_job(job_id: str) -> None:
    """작업 하나를 변환합니다. 변환 스레드에서만 부릅니다.

    상태: processing → done(segments) 또는 failed(error). 말소리가 없으면 segments가 []인 done입니다(API.md).
    성공이든 실패든 녹음 파일을 지우고, 예외를 밖으로 내보내지 않습니다.
    예외가 밖으로 나가면 변환 스레드가 죽고, 그 뒤 작업은 영원히 queued로 남기 때문입니다.

    segments는 제너레이터라서 for로 끝까지 돌 때 실제 변환이 일어납니다.
    jobs_lock은 상태를 바꾸는 짧은 순간에만 잡습니다. 변환 중에 잡으면 GET이 변환이 끝날 때까지 막힙니다.
    """
    with jobs_lock:
        job = jobs[job_id]
        job.status = "processing"

    try:
        started = time.perf_counter()
        segments, info = state["model"].transcribe(str(job.path), language="ko", vad_filter=True)
        result = []
        for seg in segments:
            text = seg.text.strip()
            if not text:
                continue
            result.append(Segment(start=round(seg.start, 2), end=round(seg.end, 2), text=text))
        # for가 끝나야 변환이 끝난 것이므로 여기서 잽니다.
        elapsed = time.perf_counter() - started
        with jobs_lock:
            job.status = "done"
            job.segments = result

        # 빈 녹음은 duration이 0일 수 있어 나누지 않습니다. 0으로 나누면 이미 done인 작업이 failed로 바뀝니다.
        rtf = elapsed / info.duration if info.duration > 0 else 0.0
        log.info(
            "변환 완료 job=%s: 녹음 %.1f초, 변환 %.1f초, RTF %.2f, 문장 %d개",
            job_id, info.duration, elapsed, rtf, len(result),
        )

    except Exception as e:
        log.exception("변환 실패 job=%s", job_id)
        with jobs_lock:
            job.status = "failed"
            job.error = str(e)

    finally:
        job.path.unlink(missing_ok=True)


def worker_loop() -> None:
    """변환 스레드의 본체. 큐에서 jobId를 하나씩 꺼내 run_job에 넘깁니다."""
    while True:
        job_id = job_queue.get()
        if job_id is None:
            break
        run_job(job_id)


def clear_jobs_dir() -> None:
    """지난번 실행에서 남은 녹음 파일을 지웁니다. 메모리의 작업 목록은 이미 사라졌으니 쓸 데가 없습니다."""
    shutil.rmtree(JOBS_DIR, ignore_errors=True)
    JOBS_DIR.mkdir(parents=True, exist_ok=True)


@asynccontextmanager
async def lifespan(app):
    # yield 앞: 서버를 켤 때 한 번. 모델을 미리 불러와 GPU·DLL 문제가 실행하는 순간 바로 드러나게 합니다.
    state["model"] = WhisperModel(MODEL, device=DEVICE, compute_type=COMPUTE)
    clear_jobs_dir()
    # daemon=True: 변환 중에 Ctrl+C로 꺼도 이 스레드가 끝나기를 기다리지 않고 프로세스가 끝납니다.
    worker = threading.Thread(target=worker_loop, name="stt-worker", daemon=True)
    worker.start()
    yield
    # yield 뒤: 서버를 끌 때. 변환 스레드에 종료 신호를 보냅니다.
    job_queue.put(None)
    state.clear()


app = FastAPI(title="Minty STT worker", lifespan=lifespan)


# 엔드포인트를 async def가 아니라 def로 둔 이유:
# def는 FastAPI가 별도 스레드풀에서 돌려서, 파일 복사처럼 블로킹 작업을 해도 이벤트 루프(다른 요청 처리)가 멈추지 않습니다.

@app.post("/transcriptions", status_code=status.HTTP_202_ACCEPTED, response_model=SubmitResponse)
def submit_transcription(response: Response, file: UploadFile = File(...)):
    job_id = str(uuid.uuid4())
    path = JOBS_DIR / f"{job_id}.webm"
    # UploadFile은 응답을 보낸 뒤 닫히므로, 변환 스레드가 쓸 수 있게 디스크에 먼저 복사합니다.
    with path.open("wb") as out:
        shutil.copyfileobj(file.file, out)

    with jobs_lock:
        jobs[job_id] = Job(id=job_id, path=path)
    job_queue.put(job_id)

    response.headers["Location"] = f"/transcriptions/{job_id}"
    return SubmitResponse(job_id=job_id, status="queued")


@app.get("/transcriptions/{job_id}", response_model=JobResponse)
def get_transcription(job_id: str):
    with jobs_lock:
        job = jobs.get(job_id)
        if job is None:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="작업을 찾을 수 없습니다")
        return JobResponse(job_id=job.id, status=job.status, segments=job.segments, error=job.error)


@app.get("/health")
def health():
    return {"ok": "model" in state, "model": MODEL, "device": DEVICE, "compute": COMPUTE}
