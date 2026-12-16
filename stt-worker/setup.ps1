# Minty STT 워커 설치 스크립트 (Windows PowerShell 5.1 / PowerShell 7)
#
# 사용법 (레포 루트에서):
#   powershell -ExecutionPolicy Bypass -File .\stt-worker\setup.ps1          # GPU PC
#   powershell -ExecutionPolicy Bypass -File .\stt-worker\setup.ps1 -Cpu     # GPU 없이 CPU로만 확인할 때
#
# 하는 일: Python 3.12 확인 → .venv 생성 → 패키지 설치 → GPU·DLL 확인
# 여러 번 실행해도 안전합니다. 이미 된 단계는 건너뜁니다.
#
# 이 파일은 UTF-8 with BOM으로 저장합니다(.editorconfig). BOM이 없으면 PowerShell 5.1이 한글을 CP949로 읽어 깨집니다.

param(
    [switch]$Cpu,
    [string]$Model = 'turbo'
)

# 'Stop'으로 두지 않는 이유: PowerShell 5.1에서는 외부 프로그램(py, pip)이 stderr에 경고만 써도
# 오류로 바뀌어 멈출 수 있습니다. 대신 외부 프로그램마다 $LASTEXITCODE를 직접 확인합니다. => 명확한 원인을 확인할 수 있습니다.
$ErrorActionPreference = 'Continue'

$WorkerDir = $PSScriptRoot
$VenvDir = Join-Path $WorkerDir '.venv'
$VenvPython = Join-Path $VenvDir 'Scripts\python.exe'
$Requirements = Join-Path $WorkerDir 'requirements.txt'
$PythonVersion = '3.12'

function Write-Step([string]$Message) {
    Write-Host ""
    Write-Host "==> $Message" -ForegroundColor Cyan
}

function Write-Ok([string]$Message) {
    Write-Host "    OK  $Message" -ForegroundColor Green
}

# 실패하면 원인과 해결 방법을 같은 형식으로 보여 주고 끝냅니다.
# 사람과 에이전트 모두 이 두 줄만 보고 다음 행동을 정할 수 있게 하려는 것입니다.
function Exit-WithHelp([string]$Cause, [string[]]$Fix) {
    Write-Host ""
    Write-Host "[실패] 원인: $Cause" -ForegroundColor Red
    foreach ($line in $Fix) {
        Write-Host "       해결: $line" -ForegroundColor Yellow
    }
    exit 1
}

# 외부 프로그램을 실행하고, 종료 코드가 0이 아니면 Exit-WithHelp로 끝냅니다.
function Invoke-Checked([scriptblock]$Command, [string]$Cause, [string[]]$Fix) {
    & $Command
    if ($LASTEXITCODE -ne 0) {
        Exit-WithHelp -Cause "$Cause (종료 코드 $LASTEXITCODE)" -Fix $Fix
    }
}

# 1. Python 3.12 ------------------------------------------------------------
Write-Step "Python $PythonVersion 확인"

if (-not (Get-Command py -ErrorAction SilentlyContinue)) {
    Exit-WithHelp -Cause "Python 실행기(py)를 찾을 수 없습니다" -Fix @(
        "https://www.python.org/downloads/ 에서 Python $PythonVersion 을 설치합니다 (설치 화면에서 'py launcher' 포함)",
        "설치한 뒤 터미널을 새로 열고 다시 실행합니다"
    )
}

$found = & py "-$PythonVersion" --version 2>$null
if ($LASTEXITCODE -ne 0) {
    Exit-WithHelp -Cause "Python $PythonVersion 이 설치되어 있지 않습니다 (설치된 버전은 'py list' 또는 'py -0'으로 확인)" -Fix @(
        "py install $PythonVersion   (Python 설치 관리자를 쓰는 경우)",
        "또는 https://www.python.org/downloads/ 에서 $PythonVersion.x 설치",
        "3.15는 faster-whisper가 쓰는 onnxruntime 설치 파일이 아직 없어 설치가 실패하므로 $PythonVersion 을 씁니다"
    )
}
Write-Ok $found

# 2. 가상환경 ---------------------------------------------------------------
Write-Step "가상환경(.venv) 준비"

if (Test-Path $VenvPython) {
    $venvVersion = & $VenvPython --version 2>$null
    if ($venvVersion -notmatch "Python $([regex]::Escape($PythonVersion))\.") {
        Exit-WithHelp -Cause ".venv가 Python $PythonVersion 이 아닌 버전으로 만들어져 있습니다 ($venvVersion)" -Fix @(
            "Remove-Item -Recurse -Force '$VenvDir'  로 지운 뒤 이 스크립트를 다시 실행합니다"
        )
    }
    Write-Ok "이미 있음 ($venvVersion), 건너뜀"
} else {
    Invoke-Checked { & py "-$PythonVersion" -m venv $VenvDir } `
        -Cause "가상환경을 만들지 못했습니다" `
        -Fix @("폴더 쓰기 권한과 디스크 공간을 확인합니다", "백신 프로그램이 python.exe를 막는지 확인합니다")
    Write-Ok "생성함: $VenvDir"
}

# 3. 패키지 설치 -------------------------------------------------------------
# 가상환경을 '활성화'하지 않고 .venv의 python.exe를 직접 부릅니다.
# 활성화 스크립트(Activate.ps1)는 실행 정책에 막힐 수 있고, 활성화를 잊는 실수도 없앨 수 있습니다.
Write-Step "패키지 설치 (처음에는 몇 분 걸립니다)"

Invoke-Checked { & $VenvPython -m pip install --upgrade pip --quiet --disable-pip-version-check } `
    -Cause "pip를 업데이트하지 못했습니다" `
    -Fix @("인터넷 연결(회사·학교 프록시)을 확인합니다")

Invoke-Checked { & $VenvPython -m pip install -r $Requirements --disable-pip-version-check } `
    -Cause "requirements.txt의 패키지를 설치하지 못했습니다" `
    -Fix @(
        "위 pip 출력의 마지막 오류 줄을 확인합니다",
        "Python 버전이 $PythonVersion 인지 확인합니다 (.venv를 지우고 다시 실행)",
        "인터넷 연결(회사·학교 프록시)을 확인합니다"
    )

Invoke-Checked { & $VenvPython -c "import faster_whisper, av, fastapi, uvicorn; print('faster-whisper', faster_whisper.__version__, '/ av', av.__version__)" } `
    -Cause "설치한 패키지를 불러오지 못했습니다" `
    -Fix @("Remove-Item -Recurse -Force '$VenvDir'  로 지운 뒤 다시 설치합니다")
Write-Ok "패키지 설치 완료"

# 4. GPU와 DLL ---------------------------------------------------------------
if ($Cpu) {
    Write-Step "GPU 확인 건너뜀 (-Cpu)"
    Write-Ok "CPU로 실행하려면: .\stt-worker\run.ps1 -Device cpu  (GPU보다 많이 느립니다)"
} else {
    Write-Step "GPU와 CUDA DLL 확인"

    if (-not (Get-Command nvidia-smi -ErrorAction SilentlyContinue)) {
        Exit-WithHelp -Cause "nvidia-smi를 찾을 수 없습니다 (NVIDIA 드라이버가 없거나 NVIDIA GPU가 아님)" -Fix @(
            "NVIDIA 드라이버를 설치합니다",
            "GPU가 없는 PC라면 -Cpu 옵션으로 다시 실행합니다. 팀원 PC는 워커 없이 STT_CLIENT=fake 로 개발할 수 있습니다"
        )
    }
    $gpu = & nvidia-smi --query-gpu=name,driver_version --format=csv,noheader 2>$null
    if ($LASTEXITCODE -ne 0) {
        Exit-WithHelp -Cause "nvidia-smi가 GPU를 읽지 못했습니다" -Fix @("NVIDIA 드라이버를 다시 설치하거나 PC를 재시작합니다")
    }
    Write-Ok "GPU: $gpu"

    # faster-whisper(CTranslate2)는 실행할 때 cuBLAS와 cuDNN DLL을 PATH에서 찾습니다.
    # 없어도 import는 되고 첫 변환 때 실패하므로, 여기서 미리 확인합니다.
    $missing = @()
    foreach ($dll in @('cublas64_12.dll', 'cudnn64_9.dll')) {
        # 출력을 먼저 다 받은 뒤 첫 줄을 고릅니다. 파이프로 Select-Object -First 1에 넘기면
        # where.exe가 중간에 끊겨서 $LASTEXITCODE가 실패 값이 됩니다.
        $paths = @(& where.exe $dll 2>$null)
        if ($LASTEXITCODE -eq 0 -and $paths.Count -gt 0) {
            Write-Ok "$dll -> $($paths[0])"
        } else {
            $missing += $dll
        }
    }
    if ($missing.Count -gt 0) {
        Exit-WithHelp -Cause "PATH에서 찾을 수 없는 DLL: $($missing -join ', ')" -Fix @(
            "방법 A: https://github.com/Purfview/whisper-standalone-win/releases 의 cuBLAS.and.cuDNN_CUDA12_win 묶음을 받아 C:\Cuda12 같은 전용 폴더에 풀고, 그 폴더를 사용자 PATH에 추가합니다",
            "방법 B: NVIDIA CUDA Toolkit 12.8 이상과 cuDNN 9(CUDA 12용)를 설치합니다",
            "RTX 50 시리즈는 CUDA 12.8 이상의 cuBLAS가 필요합니다",
            "PATH를 바꾼 뒤에는 터미널을 모두 닫고 새로 열어 다시 실행합니다"
        )
    }

    Invoke-Checked { & $VenvPython -c "import ctranslate2, sys; n = ctranslate2.get_cuda_device_count(); print('    OK  CTranslate2가 찾은 GPU 수:', n); sys.exit(0 if n > 0 else 1)" } `
        -Cause "CTranslate2가 CUDA GPU를 찾지 못했습니다" `
        -Fix @("NVIDIA 드라이버를 최신으로 업데이트합니다", "GPU 없이 확인만 하려면 -Cpu 옵션으로 다시 실행합니다")
}
# 5. 모델 미리 받기 -----------------------------------------------------------
# run에서 처음 받으면 몇 분 동안 멈춘 것처럼 보이고, 네트워크 문제가 run에서 터집니다.
# 여기서 미리 받아 두면 run은 항상 몇 초 안에 켜집니다. 이미 받은 모델이면 바로 끝납니다.
Write-Step "모델($Model) 내려받기 (처음에는 약 1.6GB)"

Invoke-Checked { & $VenvPython -c "import sys; from faster_whisper import download_model; print('    OK  모델 경로:', download_model(sys.argv[1]))" $Model } `
    -Cause "모델 $Model 을 내려받지 못했습니다" `
    -Fix @(
        "인터넷 연결(회사·학교 프록시)을 확인합니다",
        "디스크 공간이 2GB 이상 남았는지 확인합니다",
        "모델 이름이 맞는지 확인합니다 (-Model 값, 예: turbo, large-v3, small)"
    )

Write-Host ""
Write-Host "설치가 끝났습니다. 워커 실행: powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1 -Model $Model" -ForegroundColor Green
exit 0
