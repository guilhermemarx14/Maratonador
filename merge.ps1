param([string]$First,[string]$Second,[string]$Out)
Add-Type -AssemblyName System.Drawing
$imgLeft = [System.Drawing.Image]::FromFile((Resolve-Path $First).Path)
$imgRight = [System.Drawing.Image]::FromFile((Resolve-Path $Second).Path)
$gap = 40
$w = $imgLeft.Width + $gap + $imgRight.Width
$h = [Math]::Max($imgLeft.Height, $imgRight.Height)
$bmp = New-Object System.Drawing.Bitmap($w, $h)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::FromArgb(255, 16, 19, 32))
$g.DrawImage($imgLeft, 0, 0, $imgLeft.Width, $imgLeft.Height)
$g.DrawImage($imgRight, $imgLeft.Width + $gap, 0, $imgRight.Width, $imgRight.Height)
$g.Dispose(); $imgLeft.Dispose(); $imgRight.Dispose()
$bmp.Save((Join-Path (Get-Location).Path $Out), [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Output saved
