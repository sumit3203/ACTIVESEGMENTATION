# Build script for Active Segmentation (excluding TornadoVM GPU acceleration)
# This script compiles all Java source files except those requiring TornadoVM dependencies
#
# Usage: 
#   PowerShell: .\build.ps1
#   Ant: ant (requires Apache Ant to be installed)
#
# Prerequisites:
# - Java Development Kit (JDK) 8 or higher
# - All dependency JARs in the jars/ directory
# - For Ant build: Apache Ant installed and in PATH

$ErrorActionPreference = "Stop"

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Active Segmentation Build Script" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Configuration
$SRC_DIR = "src"
$BIN_DIR = "bin"
$JARS_DIR = "jars"

# Files/directories to exclude (require TornadoVM)
$EXCLUDE_PATTERNS = @(
    "*tornado*",
    "*ConvFactory*",
    "*ConvGpu*",
    "*JCudaTest*",
    "*ConvTornado*"
)

# Step 1: Check prerequisites
Write-Host "[1/4] Checking prerequisites..." -ForegroundColor Yellow

# Find Java
$javaPath = (where.exe java 2>$null)
if ([string]::IsNullOrEmpty($javaPath)) {
    Write-Host "  [FAIL] Java not found. Please install JDK 8 or higher and add to PATH." -ForegroundColor Red
    exit 1
}

# Check Java version - just verify it exists and works
Write-Host "  [OK] Java found at $javaPath" -ForegroundColor Green

# Check jars directory
if (-not (Test-Path $JARS_DIR)) {
    Write-Host "  [FAIL] Jars directory not found: $JARS_DIR" -ForegroundColor Red
    exit 1
}
$jarCount = (Get-ChildItem $JARS_DIR -Filter "*.jar" -Recurse).Count
Write-Host "  [OK] Found $jarCount JAR files in $JARS_DIR" -ForegroundColor Green

# Step 2: Build classpath
Write-Host ""
Write-Host "[2/4] Building classpath..." -ForegroundColor Yellow

$jarPaths = Get-ChildItem $JARS_DIR -Filter "*.jar" -Recurse | Select-Object -ExpandProperty FullName
$classpath = $jarPaths -join ";"
Write-Host "  [OK] Classpath built ($($jarPaths.Count) JARs)" -ForegroundColor Green

# Step 3: Compile (excluding TornadoVM files)
Write-Host ""
Write-Host "[3/4] Compiling..." -ForegroundColor Yellow

# Clean and create output directory
if (Test-Path $BIN_DIR) {
    Remove-Item -Recurse -Force $BIN_DIR
    Write-Host "  [INFO] Cleaned previous build" -ForegroundColor Cyan
}
New-Item -ItemType Directory -Path $BIN_DIR -Force | Out-Null

# Collect source files excluding TornadoVM and files that depend on it
$allSourceFiles = Get-ChildItem $SRC_DIR -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName
$includedFiles = @()
$excludedCount = 0
$excludedFilesList = @()

foreach ($file in $allSourceFiles) {
    $shouldExclude = $false
    
    # Exclude test files (require JUnit)
    if ($file -match '\\test\\') {
        $shouldExclude = $true
    }
    
    # Check for TornadoVM-related files
    if (-not $shouldExclude -and ($file -match "tornado" -or 
        $file -match "ConvFactory" -or 
        $file -match "ConvGpu" -or 
        $file -match "JCudaTest" -or 
        $file -match "ConvTornado")) {
        $shouldExclude = $true
    }
    
    # Check for files that reference ConvFactory (they depend on TornadoVM)
    if (-not $shouldExclude) {
        $content = Get-Content $file -Raw -ErrorAction SilentlyContinue
        if ($content -match 'ConvFactory') {
            $shouldExclude = $true
        }
    }
    
    # Also exclude GuiPanel, UIPanel as they depend on FilterPanel (which uses ConvFactory)
    # Also exclude Conv.java which uses ConvImplementation annotation
    if (-not $shouldExclude -and ($file -match 'GuiPanel\.java$' -or $file -match 'UIPanel\.java$' -or $file -match 'cpu\\Conv\.java$')) {
        $shouldExclude = $true
    }
    
    if ($shouldExclude) {
        $excludedCount++
        $excludedFilesList += $file
    } else {
        $includedFiles += $file
    }
}

Write-Host "  [OK] Compiling $($includedFiles.Count) source files" -ForegroundColor Green
Write-Host "  [INFO] Excluding $excludedCount TornadoVM-dependent files" -ForegroundColor Cyan
if ($excludedCount -gt 0) {
    Write-Host "  [INFO] Excluded files:" -ForegroundColor Cyan
    foreach ($f in $excludedFilesList) {
        $shortPath = $f -replace "C:\\Github\\ACTIVESEGMENTATION\\", ""
        Write-Host "    $shortPath" -ForegroundColor Gray
    }
}

if ($includedFiles.Count -eq 0) {
    Write-Host "  [FAIL] No source files to compile!" -ForegroundColor Red
    exit 1
}

# Verify ConvFactory is not in the list
$convFactoryCheck = $includedFiles | Where-Object { $_ -match "ConvFactory\.java$" }
if ($convFactoryCheck) {
    Write-Host "  [ERROR] ConvFactory.java found in compilation list!" -ForegroundColor Red
    Write-Host "  Files: $convFactoryCheck" -ForegroundColor Red
    exit 1
}

# Run compilation - use -sourcepath without passing individual files to avoid javac scanning
$startTime = Get-Date
$javacPath = Join-Path (Split-Path $javaPath -Parent) "javac.exe"
if (Test-Path $javacPath) {
    # Compile by passing file list directly (not using sourcepath for compilation)
    $result = & $javacPath -cp $classpath -d $BIN_DIR $includedFiles 2>&1
} else {
    $result = javac -cp $classpath -d $BIN_DIR $includedFiles 2>&1
}
$exitCode = $LASTEXITCODE

# Check for errors due to excluded TornadoVM dependencies
if ($exitCode -ne 0) {
    $errorOutput = $result -join "`n"
    
    # Check if error is about ConvFactory or missing symbols from excluded files
    if ($errorOutput -match "ConvFactory" -or $errorOutput -match "cannot find symbol") {
        Write-Host "  [WARN] Found dependency error. Checking for transitive dependencies..." -ForegroundColor Yellow
        
        # Find files that reference any excluded class
        $excludedClassNames = @()
        foreach ($exclFile in $excludedFilesList) {
            $className = [System.IO.Path]::GetFileNameWithoutExtension($exclFile)
            $excludedClassNames += $className
        }
        
        $newExclusions = @()
        foreach ($file in $includedFiles) {
            $content = Get-Content $file -Raw -ErrorAction SilentlyContinue
            foreach ($className in $excludedClassNames) {
                if ($content -match "\b$className\b" -and $className -ne "FilterPanel") {
                    # Check if it's actually a reference to the class (not just in a comment)
                    if ($content -match "(import|new|private|public|protected|\s)$className[\s<\(]") {
                        $newExclusions += $file
                        break
                    }
                }
            }
        }
        
        if ($newExclusions.Count -gt 0) {
            # Remove newly excluded files from included list
            foreach ($excl in $newExclusions) {
                $includedFiles = $includedFiles | Where-Object { $_ -ne $excl }
                $excludedFilesList += $excl
                $excludedCount++
            }
            
            Write-Host "  [INFO] Excluding $($newExclusions.Count) additional files with transitive dependencies" -ForegroundColor Yellow
            
            # Re-run compilation
            if (Test-Path $javacPath) {
                $result = & $javacPath -cp $classpath -d $BIN_DIR $includedFiles 2>&1
            } else {
                $result = javac -cp $classpath -d $BIN_DIR $includedFiles 2>&1
            }
            $exitCode = $LASTEXITCODE
        }
    }
}
$endTime = Get-Date
$duration = ($endTime - $startTime).TotalSeconds

if ($exitCode -eq 0) {
    Write-Host "  [OK] Compilation successful!" -ForegroundColor Green
    
    # Count compiled classes
    $classCount = (Get-ChildItem $BIN_DIR -Recurse -Filter "*.class").Count
    Write-Host ""
    Write-Host "========================================" -ForegroundColor Cyan
    Write-Host "  BUILD SUCCESSFUL" -ForegroundColor Green
    Write-Host "========================================" -ForegroundColor Cyan
    Write-Host "  Compiled classes: $classCount" -ForegroundColor White
    Write-Host "  Time elapsed:     ${duration}s" -ForegroundColor White
    Write-Host "  Output directory: $BIN_DIR" -ForegroundColor White
    Write-Host ""
    Write-Host "  Excluded (TornadoVM): $excludedCount files" -ForegroundColor Cyan
    Write-Host ""
} else {
    Write-Host "  [FAIL] Compilation failed!" -ForegroundColor Red
    Write-Host ""
    Write-Host "Errors:" -ForegroundColor Red
    $result | Select-Object -First 20 | ForEach-Object { Write-Host "  $_" -ForegroundColor Red }
    Write-Host ""
    Write-Host "========================================" -ForegroundColor Red
    Write-Host "  BUILD FAILED" -ForegroundColor Red
    Write-Host "========================================" -ForegroundColor Red
    exit 1
}
