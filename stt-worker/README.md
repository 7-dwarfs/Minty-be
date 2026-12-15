# STT 워커 (stt-worker)

회의 녹음을 텍스트로 바꾸는 Python 워커입니다. [faster-whisper](https://github.com/SYSTRAN/faster-whisper)로 GPU PC에서 돌립니다.
FE는 워커를 부르지 않습니다. Spring(`minty/`)만 HTTP로 워커를 부릅니다.

> 지금은 실행 환경만 있습니다. 서버를 켜면 모델을 불러오고 상태 확인 주소(`/health`)만 응답합니다. 변환 API는 STT 워커 작업 API 이슈에서 추가합니다.

## 누가 무엇을 하나요

| 역할 | 할 일 |
|---|---|
| 워커를 돌리는 PC (GPU가 있는 PC 한 대) | [설치](#설치) → [실행](#실행). 다른 팀원도 쓰게 하려면 [다른 PC에서 워커 쓰기](#다른-pc에서-워커-쓰기) |
| 나머지 팀원 | 설치할 것이 없습니다. 워커 없이 개발하면 Spring 설정을 기본값(`STT_CLIENT=fake`) 그대로 두고, 워커 PC의 워커를 쓰려면 [팀원 PC 설정](#팀원-pc-설정)만 바꿉니다 |

## 준비물

| 항목 | 버전 | 확인 방법 |
|---|---|---|
| Windows + PowerShell | Windows PowerShell 5.1 또는 PowerShell 7 | 기본으로 설치되어 있습니다 |
| Python | 3.12 | `py list` (또는 `py -0`) |
| NVIDIA 드라이버 | 최신 | `nvidia-smi` |
| cuBLAS(CUDA 12.8 이상), cuDNN 9 DLL | PATH에 있어야 합니다 | `where.exe cublas64_12.dll`, `where.exe cudnn64_9.dll` |

- Python은 3.12를 씁니다. 3.15는 faster-whisper가 쓰는 onnxruntime의 Windows 설치 파일이 아직 없어서 설치가 실패합니다.
- RTX 50 시리즈(예: RTX 5060)는 CUDA 12.8 이상의 cuBLAS가 필요합니다.
- DLL 준비 방법
  - 방법 A (간단): [Purfview/whisper-standalone-win 릴리스](https://github.com/Purfview/whisper-standalone-win/releases)의 `cuBLAS.and.cuDNN_CUDA12_win` 묶음을 받아 `C:\Cuda12` 같은 전용 폴더에 풀고, 그 폴더를 사용자 PATH에 추가합니다. 레포 안에는 두지 않습니다(1GB가 넘어서 커밋되면 안 됩니다).
  - 방법 B: NVIDIA CUDA Toolkit 12.8 이상과 cuDNN 9(CUDA 12용)를 설치합니다.
  - PATH를 바꾼 뒤에는 터미널을 모두 닫고 새로 엽니다. PowerShell에서는 `where`가 다른 명령이라 꼭 `where.exe`로 확인합니다.

## 설치

레포 루트에서 실행합니다. 여러 번 실행해도 안전합니다(이미 된 단계는 건너뜁니다).

```powershell
powershell -ExecutionPolicy Bypass -File .\stt-worker\setup.ps1
```

| 단계 | 하는 일 |
|---|---|
| 1 | Python 3.12가 있는지 확인합니다 |
| 2 | `stt-worker/.venv` 가상환경을 만듭니다 (이미 있으면 버전만 확인) |
| 3 | `requirements.txt`의 패키지를 설치합니다 |
| 4 | GPU, cuBLAS·cuDNN DLL, CTranslate2가 GPU를 찾는지 확인합니다 |
| 5 | Whisper 모델(기본 turbo, 약 1.6GB)을 미리 내려받습니다. 이미 받았으면 바로 끝납니다 |

실패하면 `[실패] 원인: …`과 `해결: …`이 나오고 종료 코드 1로 끝납니다. 해결 방법대로 고친 뒤 다시 실행합니다.
| 옵션 | 기본값 | 설명 |
|---|---|---|
| `-Cpu` | 꺼짐 | GPU가 없는 PC에서 CPU로만 확인할 때 붙입니다(4단계를 건너뜁니다) |
| `-Model` | `turbo` | 5단계에서 받을 모델입니다. 바꿨다면 `run.ps1`에도 같은 `-Model`을 줍니다 |

모델을 setup에서 미리 받는 이유: run에서 처음 받으면 몇 분 동안 멈춘 것처럼 보이고, 네트워크·디스크 문제가 run에서 드러납니다. setup에서 받아 두면 run은 항상 몇 초 안에 켜지고, 인터넷이 없어도 켤 수 있습니다. 모델은 사용자 폴더의 `.cache\huggingface`에 저장됩니다.

**`-ExecutionPolicy Bypass`를 붙이는 이유:** Windows는 기본 실행 정책 때문에 `.\setup.ps1`처럼 바로 실행하면 "이 시스템에서 스크립트를 실행할 수 없으므로…" 오류로 막을 수 있습니다. 이 옵션은 이번 실행에만 적용되고 PC 설정은 바꾸지 않습니다.

## 실행

```powershell
powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1
```

- `Application startup complete`가 보이면 준비된 것입니다. setup에서 모델을 받아 두었으므로 몇 초 안에 켜집니다.
- 실행 전에 포트를 다른 프로그램이 쓰고 있는지 확인하고, 쓰고 있으면 PID와 해결 방법을 보여 주고 끝납니다.
- 상태 확인: 브라우저나 `curl`로 `http://127.0.0.1:9000/health` → `{"ok":true,"model":"turbo","device":"cuda","compute":"float16"}`
- 종료: `Ctrl+C`

| 옵션 | 기본값 | 설명 |
|---|---|---|
| `-Port` | `9000` | Spring 설정 `STT_WORKER_URL`의 포트와 같아야 합니다 |
| `-Remote` | 꺼짐 | 켜면 `0.0.0.0`으로 열어 같은 네트워크의 다른 PC가 접속할 수 있습니다. 끄면 `127.0.0.1`(이 PC만) |
| `-Device` | `cuda` | `cpu`로 하면 GPU 없이 돌아갑니다(많이 느림) |
| `-Model` | `turbo` | faster-whisper 모델 이름. setup의 `-Model`과 같아야 합니다(다르면 run에서 새로 받음) |

가상환경을 활성화(`Activate.ps1`)하지 않아도 됩니다. 스크립트가 `.venv\Scripts\python.exe`를 직접 부릅니다.

## Mac에서 실행 (CPU, 확인용)

`setup.ps1`과 `run.ps1`은 Windows 전용입니다. faster-whisper(CTranslate2)는 GPU로 NVIDIA CUDA만 지원해서, Mac(Apple Silicon 포함)에서는 **CPU로만** 돌고 GPU PC보다 훨씬 느립니다. Mac 팀원은 평소에 `STT_CLIENT=fake`로 개발하고, 실제 변환이 필요하면 [팀원 PC 설정](#팀원-pc-설정)으로 GPU PC의 워커에 연결하는 것을 권장합니다. 직접 돌려 보려면 `stt-worker` 폴더에서(Python 3.12: `brew install python@3.12`):

```bash
python3.12 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
STT_DEVICE=cpu STT_COMPUTE=int8 .venv/bin/python -m uvicorn app:app --port 9000
```

`curl http://127.0.0.1:9000/health`에 `"device":"cpu"`가 나오면 됩니다. (Mac에서는 아직 실행해 보지 않았습니다. 해 보면 결과를 이 문서에 반영해 주세요.)

## 다른 PC에서 워커 쓰기

GPU PC 한 대에서 워커를 돌리고, 같은 네트워크의 팀원이 그 워커를 쓰는 방법입니다.

### 워커 PC 설정

1. **방화벽에서 포트 열기** (처음 한 번, 관리자 PowerShell에서)
   ```powershell
   New-NetFirewallRule -DisplayName "Minty STT worker (9000)" -Direction Inbound -Protocol TCP -LocalPort 9000 -RemoteAddress LocalSubnet -Action Allow
   ```
   `-RemoteAddress LocalSubnet`은 같은 네트워크에서 오는 연결만 허용합니다. 워커에는 인증이 없으므로 더 넓게 열지 않습니다.
   다 쓰고 닫을 때: `Remove-NetFirewallRule -DisplayName "Minty STT worker (9000)"`
2. **`-Remote`로 실행**
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1 -Remote
   ```
   실행하면 팀원이 넣을 주소(`STT_WORKER_URL=http://192.168.x.x:9000`)를 화면에 보여 줍니다. IP는 공유기가 바꿀 수 있으니 실행할 때마다 확인합니다(`ipconfig`의 IPv4 주소).

처음 `-Remote`로 실행할 때 Windows가 python.exe의 네트워크 접근을 허용할지 묻는 창을 띄울 수 있습니다. "허용"을 누릅니다. "취소"를 누르면 python.exe를 막는 규칙이 생겨서, 위 규칙이 있어도 접속이 안 될 수 있습니다. 그때는 "Windows Defender 방화벽 → 고급 설정 → 인바운드 규칙"에서 python.exe 차단 규칙을 지웁니다.

### 팀원 PC 설정

Spring 설정에서 **두 개**를 바꿉니다. 방화벽 설정은 필요 없습니다(Windows 방화벽은 나가는 연결을 막지 않습니다).

```properties
STT_CLIENT=whisper
STT_WORKER_URL=http://워커-PC의-IP:9000
```

`STT_CLIENT`를 바꾸지 않으면 기본값 `fake`가 그대로 쓰여서 워커를 부르지 않습니다.

### 연결이 안 될 때

| 확인 | 방법 |
|---|---|
| 팀원 PC에서 포트가 열려 있는지 | `Test-NetConnection 워커-PC의-IP -Port 9000` → `TcpTestSucceeded : True` |
| 워커를 `-Remote`로 켰는지 | 워커 화면에 `Uvicorn running on http://0.0.0.0:9000`이 보여야 합니다 |
| 같은 네트워크인지 | 두 PC의 IPv4 주소 앞 세 자리(예: `192.168.10.x`)가 같은지 봅니다. 집처럼 다른 네트워크에서는 VPN(예: Tailscale)이 따로 필요합니다 |
| Wi-Fi가 기기끼리의 통신을 막는지 | 학교·카페 Wi-Fi 중에는 AP 격리로 기기끼리 접속을 막는 곳이 있습니다. 유선 연결이나 다른 네트워크를 씁니다 |

## Spring 설정 키

`minty/src/main/resources/application.example.yaml`과 루트 `.env.example`에 있습니다.

| 환경 변수 | 설정 키 | 기본값 | 설명 |
|---|---|---|---|
| `STT_CLIENT` | `stt.client` | `fake` | `fake`: 워커 없이 가짜 결과로 개발 / `whisper`: 워커 호출 |
| `STT_WORKER_URL` | `stt.worker.url` | `http://localhost:9000` | 워커 주소 |
| `STT_WORKER_TIMEOUT` | `stt.worker.timeout` | `5s` | 워커에 보내는 HTTP 요청 한 번의 제한 시간(변환 전체 시간이 아님) |

## 자주 막히는 문제

| 증상 | 원인 | 해결 |
|---|---|---|
| `이 시스템에서 스크립트를 실행할 수 없으므로…` | 실행 정책 | `powershell -ExecutionPolicy Bypass -File …`로 실행 |
| 스크립트의 한글이 깨지거나 문법 오류 | `.ps1`이 BOM 없이 저장됨 | UTF-8 with BOM으로 저장(`.editorconfig`가 맞춤) |
| `cublas64_12.dll` / `cudnn64_9.dll` 못 찾음 | DLL이 PATH에 없음 | [준비물](#준비물)의 DLL 준비 방법 |
| `CUBLAS_STATUS_NOT_SUPPORTED` | cuBLAS가 CUDA 12.8 미만 | RTX 50 시리즈는 CUDA 12.8 이상의 cuBLAS 사용 |
| webm/m4a를 열 때 `metadata_errors` TypeError | PyAV 19와 faster-whisper 1.2.1이 맞지 않음 | `requirements.txt`의 `av<19` 고정 유지 |
| `9000 번 포트를 이미 다른 프로그램이 쓰고 있습니다` | 워커를 이미 켜 두었거나 다른 프로그램이 같은 포트를 씀 | 메시지의 PID를 `Stop-Process -Id PID`로 끄거나, `-Port 9001`로 켜고 `STT_WORKER_URL` 포트도 바꿈 |
| `.venv가 Python 3.12가 아닌 버전으로…` | 다른 Python으로 만든 가상환경 | `stt-worker\.venv`를 지우고 `setup.ps1` 다시 실행 |

## 고치는 범위

`stt-worker/`는 STT 기능 이슈(`recording` 도메인)에서 고칩니다. 실행 스크립트와 의존성 버전처럼 실행 환경을 바꾸는 일은 `[환경]` 이슈로 따로 등록합니다.
