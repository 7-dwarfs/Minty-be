"""Minty STT 워커 (실행 환경 확인용 최소 버전).

지금은 서버를 켤 때 Whisper 모델을 불러오고, 상태 확인 주소 하나만 엽니다.
모델을 미리 불러오는 이유: GPU·DLL 문제가 있으면 첫 변환 요청이 아니라 실행하는 순간 바로 드러나게 하려는 것입니다.
변환 API(POST /transcriptions 등)는 STT 워커 작업 API 이슈에서 추가합니다.

실행: run.ps1 (직접 실행하면 uvicorn app:app --port 9000)
환경 변수: STT_MODEL(기본 turbo), STT_DEVICE(cuda | cpu), STT_COMPUTE(cuda면 float16, cpu면 int8)

GET /health → {"ok": true, "model": "turbo", "device": "cuda", "compute": "float16"}
"""
import os
from contextlib import asynccontextmanager

from fastapi import FastAPI
from faster_whisper import WhisperModel

MODEL = os.getenv("STT_MODEL", "turbo")
DEVICE = os.getenv("STT_DEVICE", "cuda")
COMPUTE = os.getenv("STT_COMPUTE", "float16" if DEVICE == "cuda" else "int8")

state = {}


@asynccontextmanager
async def lifespan(app):
    # 서버를 켤 때 한 번만 불러옵니다. 모델은 setup.ps1이 미리 받아 둡니다(받지 않았으면 여기서 내려받음).
    state["model"] = WhisperModel(MODEL, device=DEVICE, compute_type=COMPUTE)
    yield
    state.clear()


app = FastAPI(title="Minty STT worker", lifespan=lifespan)


@app.get("/health")
def health():
    return {"ok": "model" in state, "model": MODEL, "device": DEVICE, "compute": COMPUTE}
