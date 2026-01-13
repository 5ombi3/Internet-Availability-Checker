Write-Host 'Looking for JAVA_HOME...'
$envJavaMachine = [Environment]::GetEnvironmentVariable('JAVA_HOME','Machine')
$envJavaUser = [Environment]::GetEnvironmentVariable('JAVA_HOME','User')
if ($envJavaMachine) { Write-Host "Machine JAVA_HOME: $envJavaMachine" }
if ($envJavaUser) { Write-Host "User JAVA_HOME: $envJavaUser" }
try { $javaWhere = & where.exe java 2>$null } catch { $javaWhere = $null }
if ($javaWhere) { Write-Host "where java: $javaWhere" }
try { $cmd = Get-Command java -ErrorAction SilentlyContinue; if ($cmd) { Write-Host "Get-Command java: $($cmd.Source)" } } catch {}
$regs = @()
try { $regs += (Get-ItemProperty 'HKLM:\SOFTWARE\JavaSoft\Java Development Kit' -ErrorAction SilentlyContinue | ForEach-Object { $_.JavaHome }) } catch {}
try { $regs += (Get-ItemProperty 'HKLM:\SOFTWARE\Wow6432Node\JavaSoft\Java Development Kit' -ErrorAction SilentlyContinue | ForEach-Object { $_.JavaHome }) } catch {}
$found = @()
$paths = @('C:\Program Files\Java','C:\Program Files (x86)\Java','C:\Program Files\Amazon Corretto','C:\Program Files\Zulu','C:\Program Files\AdoptOpenJDK','C:\ProgramData\chocolatey\lib')
foreach ($p in $paths) { if (Test-Path $p) { $dirs = Get-ChildItem $p -Directory -ErrorAction SilentlyContinue; foreach ($d in $dirs) { $found += $d.FullName } } }
foreach ($root in @('C:\Program Files','C:\Program Files (x86)')) { if (Test-Path $root) { $matches = Get-ChildItem -Path $root -Filter javac.exe -Recurse -ErrorAction SilentlyContinue -Force | Select-Object -First 10 -ExpandProperty FullName; foreach ($m in $matches) { $jdkBin = Split-Path -Parent $m; if ((Split-Path -Leaf $jdkBin) -eq 'bin') { $found += Split-Path -Parent $jdkBin } else { $found += $jdkBin } } } }
$all = @(($found + $regs) | Sort-Object -Unique)
if ($all.Count -eq 0) { Write-Host 'No JDKs detected'; exit 2 }
Write-Host 'Detected JDKs:'
$all | ForEach-Object { Write-Host $_ }
$candidate = $all | Select-Object -Last 1
Write-Host "Using candidate: $candidate"
$env:JAVA_HOME = $candidate
Write-Host "JAVA_HOME set to $env:JAVA_HOME"
Write-Host "Gradle -version output:"
& .\gradlew.bat -version
if ($LASTEXITCODE -ne 0) { Write-Host 'Gradle -version failed' }
Write-Host 'Running Gradle clean, tests, assemble...'
& .\gradlew.bat clean testDebugUnitTest assembleDebug --console=plain
exit $LASTEXITCODE
