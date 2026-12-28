using namespace System.Drawing
using namespace System.Drawing.Drawing2D
Add-Type -AssemblyName System.Drawing
$icon=[Bitmap]::new(512,512,[Imaging.PixelFormat]::Format32bppArgb)
$canvas=[Graphics]::FromImage($icon)
$canvas.SmoothingMode='AntiAlias'
$bg=[LinearGradientBrush]::new([Rectangle]::new(0,0,512,512),[ColorTranslator]::FromHtml('#28323D'),[ColorTranslator]::FromHtml('#090C10'),90.0)
$canvas.FillRectangle($bg,0,0,512,512)
$canvas.TranslateTransform(256,256);$canvas.ScaleTransform(6.7,6.7);$canvas.TranslateTransform(-54,-54)
[xml]$vector=Get-Content "$PSScriptRoot/../../app/src/main/res/drawable/ic_launcher_foreground.xml" -Raw
foreach($part in $vector.vector.path){
 foreach($section in ($part.pathData -split 'M')){
  if(!$section.Trim()){continue}
  [PointF[]]$pts=foreach($match in [regex]::Matches($section,'([\d.]+),([\d.]+)')){
   [PointF]::new([float]$match.Groups[1].Value,[float]$match.Groups[2].Value)
  }
  if($part.strokeColor){
   $pen=[Pen]::new([ColorTranslator]::FromHtml($part.strokeColor),[float]$part.strokeWidth)
   $canvas.DrawLines($pen,$pts);$pen.Dispose()
  }else{
   $brush=[SolidBrush]::new([ColorTranslator]::FromHtml($part.fillColor))
   $canvas.FillPolygon($brush,$pts);$brush.Dispose()
  }
 }
}
foreach($lang in 'de','en'){$icon.Save("$PSScriptRoot/PlayStore/$lang/icon.png",[Imaging.ImageFormat]::Png)}
$canvas.Dispose();$icon.Dispose();$bg.Dispose()
