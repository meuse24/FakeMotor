using namespace System.Drawing
using namespace System.Drawing.Drawing2D
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
Set-Location $PSScriptRoot
$root=$PWD.Path
$lime=[SolidBrush]::new([Color]::FromArgb(204,255,36))
$white=[Brushes]::White
$tiles=[Image]::FromFile("$root/tiles.png")
$hero=[Image]::FromFile("$root/cover.png")
$driver=[Image]::FromFile("$root/driver.png")
function Start-Canvas($width,$height){
 $script:bmp=[Bitmap]::new($width,$height,[Imaging.PixelFormat]::Format24bppRgb)
 $script:g=[Graphics]::FromImage($bmp)
 $g.SmoothingMode='AntiAlias';$g.InterpolationMode='HighQualityBicubic';$g.PixelOffsetMode='HighQuality'
 $g.Clear([Color]::FromArgb(8,11,14))
}
function Save-Canvas($name){
 $bmp.Save($name,[Imaging.ImageFormat]::Png)
 $g.Dispose();$bmp.Dispose()
}
function Draw-Headline($line,$x,$y,$brush){
 $path=[GraphicsPath]::new()
 $path.AddString($line,[FontFamily]::new('Impact'),0,100,[PointF]::new(0,0),[StringFormat]::GenericTypographic)
 $b=$path.GetBounds()
 $sy=111/$b.Height;$sx=[Math]::Min(607/$b.Width,$sy)
 $mat=[Matrix]::new($sx,0,(-.13*$sy),$sy,($x-$sx*$b.X+.13*$sy*$b.Bottom),($y-$b.Y*$sy))
 $path.Transform($mat);$g.FillPath($brush,$path);$path.Dispose();$mat.Dispose()
}
$names='01-real-drive','02-engines','03-sound','04-sprint','05-diagnostics','06-setup'
foreach($lang in 'de','en'){
 $out="$root/PlayStore/$lang"
 New-Item -ItemType Directory -Force $out | Out-Null
 Start-Canvas 1024 500
 $g.DrawImage($hero,[Rectangle]::new(0,0,1024,500),[Rectangle]::new(0,10,1774,866),[GraphicsUnit]::Pixel)
 Save-Canvas "$out/feature-graphic.png"
 $titles=if($lang -eq 'de'){'E-AUTO.|V8-SOUND.','FÜNF|MOTOREN.','DEIN MIX.|DEIN SOUND.','0 AUF 100.|AUF DEM SOFA.','TEMPO UND|DREHZAHL.','DEIN AUTO.|DEIN SETUP.'}else{'YOUR EV.|V8 SOUND.','FIVE|ENGINES.','YOUR MIX.|YOUR SOUND.','0 TO 100.|ON THE SOFA.','SPEED AND|RPM.','YOUR CAR.|YOUR SETUP.'}
 foreach($dev in 'phone','tablet-7','tablet-10'){
  New-Item -ItemType Directory -Force "$out/$dev" | Out-Null
  for($i=0;$i -lt 6;$i++){
   $src="$root/../work/store/red/$lang/$dev/$($i+1).png"
   $extra="$root/../work/store/extra/$lang/$dev/$($i+1).png"
   if(Test-Path $extra){$src=$extra}
   if($dev -eq 'phone' -and $i -eq 2){$src="$root/../work/store/sprint/$lang/$dev/3.png"}
   if(!(Test-Path $src)){throw "Missing $src"}
   $shot=[Image]::FromFile($src)
   if($dev -eq 'phone'){
    Start-Canvas 1080 1920
    $texture=$tiles
    $rect=switch($i){
     0 {[Rectangle]::new(631,120,615,350)}
     1 {[Rectangle]::new(8,67,608,350)}
     2 {$texture=$hero;[Rectangle]::new(470,253,570,342)}
     3 {[Rectangle]::new(8,780,608,350)}
     4 {$texture=$driver;[Rectangle]::new(0,20,550,360)}
     5 {[Rectangle]::new(635,737,611,350)}
    }
    $g.DrawImage($texture,[Rectangle]::new(452,0,628,360),$rect,[GraphicsUnit]::Pixel)
    $brush=[LinearGradientBrush]::new([Rectangle]::new(450,0,327,360),[Color]::FromArgb(8,11,14),[Color]::FromArgb(0,8,11,14),0.0)
    $g.FillRectangle($brush,450,0,326,360);$brush.Dispose()
    $lines=$titles[$i].Split('|')
    Draw-Headline $lines[0] 46 48 $white
    Draw-Headline $lines[1] 46 183 $lime
    $g.FillRectangle($lime,0,354,1080,6)
    $g.SetClip([Rectangle]::new(0,360,1080,1560));$g.DrawImageUnscaled($shot,0,300)
   }else{
    $height=[int]($shot.Width*9/16)
    Start-Canvas $shot.Width $height
    $g.DrawImageUnscaled($shot,0,([int](($height-$shot.Height)/2)))
   }
   Save-Canvas "$out/$dev/$($names[$i]).png"
   $shot.Dispose()
  }
 }
}
$hero.Dispose();$tiles.Dispose();$driver.Dispose()

