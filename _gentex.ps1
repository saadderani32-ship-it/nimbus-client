Add-Type -AssemblyName System.Drawing
function Save-Png($bmp, $path){ $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose() }
$dir = 'C:\Users\saadd\AppData\Local\Temp\opencode\nimbus-client-source-2\nimbus-client-source\src\main\resources\assets\nimbus\textures\item'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
function New-Tex($w,$h,$bg){ $b = New-Object System.Drawing.Bitmap($w,$h); $g=[System.Drawing.Graphics]::FromImage($b); $g.Clear($bg); $g.Dispose(); return $b }

$materials = @{
  wooden = @{ blade1='#C9A46A'; blade2='#A97943'; bladeEdge='#E6D3A3'; handle1='#8A5A2B'; handle2='#6E4420'; handleGrip='#5A3718'; pin='#C8B07A' }
  stone  = @{ blade1='#9A9A9A'; blade2='#7F7F7F'; bladeEdge='#D0D0D0'; handle1='#8B8B8B'; handle2='#6F6F6F'; handleGrip='#5E5E5E'; pin='#CFCFCF' }
  iron   = @{ blade1='#D8D8D8'; blade2='#BFC3C7'; bladeEdge='#F5F7FA'; handle1='#AEB4BA'; handle2='#8F969D'; handleGrip='#6E757C'; pin='#E6E9ED' }
  golden = @{ blade1='#F6D36A'; blade2='#E2B93B'; bladeEdge='#FFF2A8'; handle1='#D8B24A'; handle2='#B98F24'; handleGrip='#8F6A14'; pin='#FFE58A' }
  diamond= @{ blade1='#6FE7E0'; blade2='#3CCFC6'; bladeEdge='#CFFFFB'; handle1='#4BC7C0'; handle2='#2FA39D'; handleGrip='#1F6F74'; pin='#B8FFFA' }
  netherite=@{ blade1='#5A575A'; blade2='#3F3B40'; bladeEdge='#8A868B'; handle1='#3A3538'; handle2='#2A2629'; handleGrip='#1A181A'; pin='#8C7A63' }
}

foreach($name in $materials.Keys){
  $m = $materials[$name]
  $b = New-Tex 16 16 ([System.Drawing.ColorTranslator]::FromHtml($m.blade2))
  $g=[System.Drawing.Graphics]::FromImage($b)
  $c1=[System.Drawing.ColorTranslator]::FromHtml($m.blade1)
  $c2=[System.Drawing.ColorTranslator]::FromHtml($m.blade2)
  $edge=[System.Drawing.ColorTranslator]::FromHtml($m.bladeEdge)
  $pin=[System.Drawing.ColorTranslator]::FromHtml($m.pin)
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){ $col = if((($x+$y)%2)-eq 0){$c1}else{$c2}; $b.SetPixel($x,$y,$col) } }
  for($y=1;$y -lt 15;$y++){ $b.SetPixel(2,$y,$edge); $b.SetPixel(3,$y,$c1) }
  for($y=1;$y -lt 15;$y++){ $p=$b.GetPixel(13,$y); $b.SetPixel(13,$y,[System.Drawing.Color]::FromArgb([Math]::Max(0,$p.R-35),[Math]::Max(0,$p.G-35),[Math]::Max(0,$p.B-35))) }
  $b.SetPixel(7,12,$pin); $b.SetPixel(8,12,$pin); $b.SetPixel(7,13,[System.Drawing.Color]::FromArgb(90,0,0,0)); $b.SetPixel(8,13,[System.Drawing.Color]::FromArgb(90,0,0,0))
  $g.Dispose(); Save-Png $b ($dir + '\' + $name + '_blade.png')

  $htex = New-Tex 16 16 ([System.Drawing.ColorTranslator]::FromHtml($m.handle2))
  $h1=[System.Drawing.ColorTranslator]::FromHtml($m.handle1)
  $h2=[System.Drawing.ColorTranslator]::FromHtml($m.handle2)
  $hg=[System.Drawing.ColorTranslator]::FromHtml($m.handleGrip)
  $pinC=[System.Drawing.ColorTranslator]::FromHtml($m.pin)
  for($y=0;$y -lt 16;$y++){ for($x=0;$x -lt 16;$x++){ $col = if((($x+$y)%3)-eq 0){$h2}else{$h1}; $htex.SetPixel($x,$y,$col) } }
  for($y=3;$y -lt 14;$y+=2){ for($x=3;$x -lt 13;$x++){ $htex.SetPixel($x,$y,$hg) } }
  for($x=1;$x -lt 15;$x++){ $p=$htex.GetPixel($x,1); $htex.SetPixel($x,1,[System.Drawing.Color]::FromArgb([Math]::Min(255,$p.R+20),[Math]::Min(255,$p.G+20),[Math]::Min(255,$p.B+20))) }
  foreach($py in @(2,13)){ $htex.SetPixel(7,$py,$pinC); $htex.SetPixel(8,$py,$pinC); $htex.SetPixel(7,($py+1),[System.Drawing.Color]::FromArgb(100,30,30,30)); $htex.SetPixel(8,($py+1),[System.Drawing.Color]::FromArgb(100,30,30,30)) }
  Save-Png $htex ($dir + '\' + $name + '_handle.png')
}
Write-Output OK
