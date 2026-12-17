"""녹음 파일을 받아 변환이 끝난 뒤 결과를 반환하는 STT 워커입니다."""

import logging
import os
import shutil
import tempfile
import threading
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, UploadFile
from faster_whisper import WhisperModel
from pydantic import BaseModel

MODEL = os.getenv("STT_MODEL", "turbo")
DEVICE = os.getenv("STT_DEVICE", "cuda")
COMPUTE = os.getenv("STT_COMPUTE", "float16" if DEVICE == "cuda" else "int8")
log = logging.getLogger("uvicorn.error")
state = {}
model_lock = threading.Lock()


class Segment(BaseModel):
    start: float
    end: float
    text: str


class TranscriptionResponse(BaseModel):
    segments: list[Segment]


@asynccontextmanager
async def lifespan(app):
    state["model"] = WhisperModel(MODEL, device=DEVICE, compute_type=COMPUTE)
    yield
    state.clear()


app = FastAPI(title="Minty STT worker", lifespan=lifespan)


@app.post("/transcriptions", response_model=TranscriptionResponse)
def submit_transcription(file: UploadFile = File(...)):
    path = None
    try:
        with tempfile.NamedTemporaryFile(suffix=".webm", delete=False) as temp:
            path = Path(temp.name)
            shutil.copyfileobj(file.file, temp)
        # 모델은 동시에 하나의 녹음만 변환합니다. def 엔드포인트는 이벤트 루프를 막지 않습니다.
        with model_lock:
            segments, _ = state["model"].transcribe(str(path), language="ko", vad_filter=True)
            result = [
                Segment(start=round(seg.start, 2), end=round(seg.end, 2), text=seg.text.strip())
                for seg in segments if seg.text.strip()
            ]
        return TranscriptionResponse(segments=result)
    except Exception as exception:
        log.exception("STT 변환 실패")
        raise HTTPException(status_code=500, detail="STT 변환에 실패했습니다") from exception
    finally:
        if path is not None:
            path.unlink(missing_ok=True)
        file.file.close()


@app.get("/health")
def health():
    return {"ok": "model" in state, "model": MODEL, "device": DEVICE, "compute": COMPUTE}
