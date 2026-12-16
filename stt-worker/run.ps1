# Minty STT 워커 실행 스크립트 (setup.ps1을 먼저 한 번 실행합니다)
#
# 사용법 (레포 루트에서):
#   powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1                # 이 PC에서만 접속 (127.0.0.1:9000)
#   powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1 -Remote        # 같은 네트워크의 팀원도 접속 (0.0.0.0:9000)
#   powershell -ExecutionPolicy Bypass -File .\stt-worker\run.ps1 -Device cpu    # GPU 없이 실행
#
# 종료: Ctrl+C
# 이 파일은 UTF-8 with BOM으로 저장합니다(.editorconfig). BOM이 없으면 PowerShell 5.1이 한글을 CP949로 읽어 깨집니다.

param(
    [int]$Port = 9000,
    [switch]$Remote,
    [ValidateSet('cuda', 'cpu')]
    [string]$Device = 'cuda',
    [string]$Model = 'turbo'
)

$ErrorActionPreference = 'Continue'

$WorkerDir = $PSScriptRoot
$VenvPython = Join-Path $WorkerDir '.venv\Scripts\python.exe'

if (-not (Test-Path $VenvPython)) {
    Write-Host "[실패] 원인: 가상환경(.venv)이 없습니다" -ForegroundColor Red
    Write-Host "       해결: 먼저 powershell -ExecutionPolicy Bypass -File .\stt-worker\setup.ps1 을 실행합니다" -ForegroundColor Yellow
    exit 1
}

# 포트를 다른 프로그램(또는 이미 켜 둔 워커)이 쓰고 있으면 uvicorn이 WinError 10048만 보여 주고 끝나므로,
# 실행 전에 확인해서 누가 쓰고 있는지와 해결 방법을 보여 줍니다.
$listener = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener) {
    $owner = Get-Process -Id $listener.OwningProcess -ErrorAction SilentlyContinue
    $ownerName = if ($owner) { $owner.ProcessName } else { '알 수 없음' }
    Write-Host "[실패] 원인: $Port 번 포트를 이미 다른 프로그램이 쓰고 있습니다 (PID $($listener.OwningProcess), $ownerName, 주소 $($listener.LocalAddress))" -ForegroundColor Red
    Write-Host "       해결: 워커를 이미 켜 두었다면 그 창에서 Ctrl+C로 끄거나 Stop-Process -Id $($listener.OwningProcess) 로 끕니다" -ForegroundColor Yellow
    Write-Host "       해결: 다른 포트로 켜려면 -Port 9001 처럼 바꾸고, Spring의 STT_WORKER_URL 포트도 같이 바꿉니다" -ForegroundColor Yellow
    exit 1
}

# 기본은 이 PC에서만 접속할 수 있게 엽니다. 워커에는 인증이 없어서,
# 0.0.0.0으로 열면 같은 네트워크의 누구나 작업을 보낼 수 있기 때문입니다.
$BindHost = if ($Remote) { '0.0.0.0' } else { '127.0.0.1' }

$env:STT_MODEL = $Model
$env:STT_DEVICE = $Device
$env:STT_COMPUTE = if ($Device -eq 'cuda') { 'float16' } else { 'int8' }

Write-Host "STT 워커를 켭니다: model=$Model, device=$Device, compute=$($env:STT_COMPUTE)" -ForegroundColor Cyan
Write-Host "'Application startup complete'가 보이면 준비된 것입니다. (setup.ps1에서 받지 않은 모델이면 지금 내려받느라 몇 분 걸립니다)"
Write-Host "상태 확인: http://127.0.0.1:$Port/health"

if ($Remote) {
    # 팀원이 STT_WORKER_URL에 넣을 주소를 보여 줍니다 (루프백, 자동 할당 169.254.x.x 제외)
    $ips = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
        Select-Object -ExpandProperty IPAddress
    Write-Host ""
    Write-Host "같은 네트워크의 팀원은 Spring 설정을 이렇게 바꿉니다:" -ForegroundColor Cyan
    Write-Host "    STT_CLIENT=whisper"
    foreach ($ip in $ips) {
        Write-Host "    STT_WORKER_URL=http://${ip}:$Port"
    }
    Write-Host "방화벽에서 $Port 번 포트를 열어야 합니다 (stt-worker/README.md의 '다른 PC에서 워커 쓰기')." -ForegroundColor Yellow
}
Write-Host ""

# --app-dir로 app.py 위치를 알려 주므로, 어느 폴더에서 실행해도 됩니다.
& $VenvPython -m uvicorn app:app --app-dir $WorkerDir --host $BindHost --port $Port
exit $LASTEXITCODE
