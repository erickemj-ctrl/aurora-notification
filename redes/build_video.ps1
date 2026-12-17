# Construye el vídeo unificado para redes: intro + tourA + tourB + outro (1080x1920)
$ff = "C:\Users\erick\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.1-full_build\bin\ffmpeg.exe"
$root = "C:\Users\erick\Desktop\Aurora Notificaciones"
$ev = "$root\evidencias\F62_20261217"
$out = "$root\redes"
New-Item -ItemType Directory -Path $out -Force | Out-Null
$font = "C\:/Windows/Fonts/segoeui.ttf"

# 1) INTRO (3.4 s): banner con zoom suave + fundidos, fondo desenfocado
& $ff -y -loglevel error -i "$root\beta\banner-0.3.0.jpg" -filter_complex `
  "[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=24:6,eq=brightness=-0.25[bg];[0:v]scale=1080:-2[fg];[bg][fg]overlay=(W-w)/2:(H-h)/2,zoompan=z='min(1.0+0.0009*on,1.06)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=102:s=1080x1920:fps=30,fade=t=in:st=0:d=0.5,fade=t=out:st=2.9:d=0.5,format=yuv420p[v]" `
  -map "[v]" -c:v libx264 -preset medium -crf 20 "$out\intro.mp4"
Write-Output "intro OK"

# 2) OUTRO (4 s): icono + URL
& $ff -y -loglevel error -i "$root\beta\poster-aurora.jpg" -filter_complex `
  "[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=30:8,eq=brightness=-0.35[bg];[0:v]scale=880:880[ic];[bg][ic]overlay=(W-w)/2:430,drawtext=fontfile='$font':text='erickemj-ctrl.github.io/aurora-notification':fontsize=44:fontcolor=white:x=(w-text_w)/2:y=1420:shadowcolor=0x000000:shadowx=2:shadowy=2,zoompan=z='min(1.0+0.0007*on,1.05)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=120:s=1080x1920:fps=30,fade=t=in:st=0:d=0.5,fade=t=out:st=3.4:d=0.6,format=yuv420p[v]" `
  -map "[v]" -c:v libx264 -preset medium -crf 20 "$out\outro.mp4"
Write-Output "outro OK"

# 3) TOMA A (0-21.5 s): hub + Apariencia + Animaciones + Acciones + Posicion
& $ff -y -loglevel error -t 21.5 -i "$ev\tourA.mp4" -filter_complex `
  "[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=20:5,eq=brightness=-0.18[bg];[0:v]scale=-2:1920[fg];[bg][fg]overlay=(W-w)/2:0,format=yuv420p[v]" `
  -map "[v]" -r 30 -c:v libx264 -preset medium -crf 20 "$out\tomaA.mp4"
Write-Output "tomaA OK"

# 4) TOMA B (0-37 s): scroll + Permisos + Informacion + DEMO completa
& $ff -y -loglevel error -t 37 -i "$ev\tourB.mp4" -filter_complex `
  "[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=20:5,eq=brightness=-0.18[bg];[0:v]scale=-2:1920[fg];[bg][fg]overlay=(W-w)/2:0,format=yuv420p[v]" `
  -map "[v]" -r 30 -c:v libx264 -preset medium -crf 20 "$out\tomaB.mp4"
Write-Output "tomaB OK"

# 5) CONCATENADO
Set-Content -Path "$out\lista.txt" -Value @(
  "file 'intro.mp4'",
  "file 'tomaA.mp4'",
  "file 'tomaB.mp4'",
  "file 'outro.mp4'"
) -Encoding ASCII
& $ff -y -loglevel error -f concat -safe 0 -i "$out\lista.txt" -c copy "$out\Tour_Aurora_Ring.mp4"
Write-Output "concat OK"

Get-ChildItem $out -Filter *.mp4 | ForEach-Object { Write-Output ("{0}  {1} MB" -f $_.Name, [math]::Round($_.Length / 1MB, 1)) }
