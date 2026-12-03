param([string] $JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
if (!$JavaHome) { throw 'Set JAVA_HOME or pass -JavaHome.' }
$project = Split-Path -Parent $PSScriptRoot
$output = Join-Path $project ('build/check-' + [guid]::NewGuid().ToString('N'))
$null = New-Item -ItemType Directory -Force $output
$extension = if ($IsWindows) { '.exe' } else { '' }
$java = Join-Path $JavaHome "bin/java$extension"
$javac = Join-Path $JavaHome "bin/javac$extension"
& $javac -encoding UTF-8 -d $output "$project/app/src/main/java/app/startupsteps/Curriculum.java" "$PSScriptRoot/CurriculumCheck.java"
& $java -cp $output app.startupsteps.CurriculumCheck "$project/app/src/main/assets"
