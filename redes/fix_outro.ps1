# Outro nuevo con el icono actual de la app + reconcatenado
$ff = "C:\Users\erick\AppData\Local\Microsoft\WinGet\Packages\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\ffmpeg-9.1-full_build\bin\ffmpeg.exe"
$root = "C:\Users\erick\Desktop\Aurora Notificaciones"
$out = "$root\redes"
$font = "C\:/Windows/Fonts/segoeui.ttf"

# OUTRO (4 s): aurora de fondo (assets actuales) + icono neon + URL
& $ff -y -loglevel error -i "$root\app\src\main\res\drawable\ic_launcher_foreground_neon.png" -filter_complex `
  "[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=30:8,eq=brightness=-0.3[bg];[0:v]scale=860:860[ic];[bg][ic]overlay=(W-w)/2:430,drawtext=fontfile='$font':text='Aurora Ring':fontsize=64:fontcolor=white:x=(w-text_w)/2:y=1360:shadowcolor=0x000000:shadowx=2:shadowy=2,drawtext=fontfile='$font':text='erickemj-ctrl.github.io/aurora-notification':fontsize=42:fontcolor=white:x=(w-text_w)/2:y=1470:shadowcolor=0x000000:shadowx=2:shadowy=2,zoompan=z='min(1.0+0.0007*on,1.05)':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=120:s=1080x1920:fps=30,fade=t=in:st=0:d=0.5,fade=t=out:st=3.4:d=0.6,format=yuv420p[v]" `
  -map "[v]" -c:v libx264 -preset medium -crf 20 "$out\outro.mp4"
Write-Output "outro nuevo OK"

# Reconcatenar
& $ff -y -loglevel error -f concat -safe 0 -i "$out\lista.txt" -c copy "$out\Tour_Aurora_Ring.mp4"
Write-Output "concat OK"

# Frame de verificacion del cierre (frame 1960)
& $ff -y -loglevel error -i "$out\Tour_Aurora_Ring.mp4" -vf "select=gte(n\,1955)" -frames:v 1 "$out\final_outro_check.png"
Write-Output "check listo"

Get-ChildItem $out -Filter *.mp4 | ForEach-Object { Write-Output ("{0}  {1} MB" -f $_.Name, [math]::Round($_.Length / 1MB, 1)) }
