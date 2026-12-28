param([string]$ffmpeg = "ffmpeg")

# if ffmpeg is not in PATH - check known locations
if (-not (Get-Command $ffmpeg -ErrorAction SilentlyContinue)) {
    $candidates = @(
        "C:\ffmpeg\bin\ffmpeg.exe",
        "$env:LOCALAPPDATA\Microsoft\WinGet\Links\ffmpeg.exe"
    )
    $found = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
    if ($found) { $ffmpeg = $found }
    else {
        Write-Host "ffmpeg not found. Install first:"
        Write-Host "winget install --id Gyan.FFmpeg"
        exit 1
    }
}

$src = "out_video"
$dst = "src\main\resources\video"
New-Item -ItemType Directory -Path $dst -Force | Out-Null

Get-ChildItem "$src\V*.mp4" | ForEach-Object {
    $id  = $_.BaseName.ToLower()      # V00 -> v00 (fixed!)
    $out = Join-Path $dst "$id.webm"
    Write-Host "Converting $($_.Name) -> $out"
    & $ffmpeg -y -i $_.FullName -c:v libvpx -b:v 1M -c:a libvorbis $out
}
Write-Host "Done. Files in $dst"
