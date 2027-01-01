using namespace System.Drawing
using namespace System.Drawing.Drawing2D
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
Set-Location $PSScriptRoot
$hero=[Image]::FromFile("$pwd/source/v8.png")
$lime=[SolidBrush]::new([Color]::FromArgb(204,255,36))
$white=[Brushes]::White
function Start-Art($w,$h){
 $script:b=[Bitmap]::new($w,$h,[Imaging.PixelFormat]::Format24bppRgb)
 $script:g=[Graphics]::FromImage($b)
 $g.InterpolationMode='HighQualityBicubic';$g.SmoothingMode='AntiAlias';$g.PixelOffsetMode='HighQuality'
 $g.Clear([Color]::FromArgb(6,9,12))
}
function Save-Art($path){
 $b.Save("$pwd/$path",[Imaging.ImageFormat]::Png);$g.Dispose();$b.Dispose()
}
function Draw-Type($line,$x,$y,$height,$width,$brush,$font='Impact'){
 $p=[GraphicsPath]::new()
 $p.AddString($line,[FontFamily]::new($font),0,100,[PointF]::new(0,0),[StringFormat]::GenericTypographic)
 $r=$p.GetBounds();$sy=$height/$r.Height;$sx=[Math]::Min(($width-.13*$height)/$r.Width,$sy)
 $m=[Matrix]::new($sx,0,(-.13*$sy),$sy,($x-$sx*$r.X+.13*$sy*$r.Bottom),($y-$r.Y*$sy))
 $p.Transform($m);$g.FillPath($brush,$p);$p.Dispose();$m.Dispose()
}
$tiles=[Image]::FromFile("$pwd/../Redline/tiles.png")
$cover=[Image]::FromFile("$pwd/../Redline/cover.png")
$names='cockpit','sprint','gps','workshop','sound','dyno','setup','manual'
foreach($lang in 'de','en'){
 $titles=if($lang -eq 'de'){'DEIN V8.|DEIN COCKPIT.','AMPEL AUS.|VOLLGAS!','DEIN TEMPO.|DEIN SOUND.','MEHR PS|FÜR DEN V8.','GIB DEM V8|DEINEN KLANG.','AB AUF DEN|PRÜFSTAND.','SIEBEN|MOTOREN.','DU SCHALTEST.|DU GIBST GAS.'}else{'YOUR V8.|YOUR COCKPIT.','LIGHTS OUT.|FULL THROTTLE!','YOUR SPEED.|YOUR SOUND.','MORE POWER|FOR YOUR V8.','SHAPE YOUR|V8 SOUND.','TAKE IT TO|THE DYNO.','SEVEN|ENGINES.','YOU SHIFT.|YOU DRIVE.'}
 New-Item -ItemType Directory -Force $lang | Out-Null
 Copy-Item source/icon.png "$lang/icon.png" -Force
 Start-Art 1024 500
 $g.DrawImage($hero,0,-6,1024,512)
 Draw-Type 'M24' 79 116 49 160 $lime
 Draw-Type 'FAKEMOTOR' 68 180 106 427 $white
 $sub=if($lang -eq 'de'){'MOTORSOUND FÜR DEIN AUTO'}else{'ENGINE SOUND FOR YOUR CAR'}
 Draw-Type $sub 72 310 27 390 $lime
 Save-Art "$lang/feature-graphic.png"
 foreach($dev in 'phone','tablet-7','tablet-10'){
  New-Item -ItemType Directory -Force "$lang/$dev" | Out-Null
  foreach($i in 1..8){
   $shot=[Image]::FromFile("$pwd/source/$dev/$lang$i.png")
   $w=$shot.Width;$h=$shot.Height
   if(($i -eq 8) -ne ($w -gt $h)){throw "$dev $i $w x $h"}
   Start-Art $w $h
   $wide=$i -eq 8
   $s=$h/1920
   $hh=[int](300*$s)
   $rw=[int]($w*.83)
   $rx=[int](($w-$rw)/2)
   $rh=[int]($h*.83)
   $ry=[int]($h*.16)
   $g.DrawImage($hero,[Rectangle]::new(($w-2*$hh),0,(2*$hh),$hh))
   $g.FillRectangle([Brushes]::Black,0,0,($w-2*$hh+2),$hh)
   if($i -ne 1){
    $img=$tiles
    $src=switch($i){
     2 {$img=$cover;[Rectangle]::new(0,0,630,550)}
     3 {[Rectangle]::new(632,100,615,405)}
     4 {[Rectangle]::new(6,45,612,425)}
     5 {$img=$cover;[Rectangle]::new(466,210,710,460)}
     6 {$img=$hero;[Rectangle]::new(952,258,765,500)}
     7 {$img=$hero;[Rectangle]::new(733,0,1038,859)}
     8 {[Rectangle]::new(4,720,615,450)}
    }
    $bw=[int]($hh*$src.Width/$src.Height)
    $g.FillRectangle([Brushes]::Black,0,0,$w,$hh)
    $g.DrawImage($img,[Rectangle]::new(($w-$bw),0,$bw,$hh),$src,[GraphicsUnit]::Pixel)
    $fade=[Rectangle]::new(($w-$bw-1),0,[int]($bw*.45),$hh)
    $brush=[LinearGradientBrush]::new($fade,[Color]::Black,[Color]::Transparent,0.0)
    $g.FillRectangle($brush,$fade);$brush.Dispose()
   }
   $bar=[LinearGradientBrush]::new([Rectangle]::new(0,$hh,$w,($h-$hh)),[Color]::FromArgb(42,52,61),[Color]::FromArgb(4,6,9),28.0)
   $g.FillRectangle($bar,0,$hh,$w,($h-$hh));$bar.Dispose()
   $lines=$titles[$i-1].Split('|')
   $size=96*$s
   if($wide){
     Draw-Type ($lines[0]+' '+$lines[1]) $rx (80*$s) (118*$s) ($w*.66) $lime
   }else{
     Draw-Type $lines[0] ($rx+8) (36*$s) $size ($w*.59) $white
     Draw-Type $lines[1] $rx (154*$s) $size ($w*.60) $lime
   }
   $g.FillRectangle($lime,0,($hh-5),$w,5)
   $g.FillRectangle([Brushes]::Black,($rx-6),($ry-6),($rw+12),($rh+12))
   $g.DrawImage($shot,$rx,$ry,$rw,$rh)
   $shot.Dispose()
   Save-Art ("$lang/$dev/0$i-"+$names[$i-1]+'.png')
  }
 }
}
$hero.Dispose()
$tiles.Dispose();$cover.Dispose()
