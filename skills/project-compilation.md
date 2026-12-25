# Project Compilation Skill

This skill guides you through compiling the Active Segmentation project using Apache Ant.

## 🎯 Objective

Compile the Active Segmentation Java project to produce runnable ImageJ plugin JAR files, with support for optional GPU backends.

---

## 📋 Prerequisites

### Required Tools

| Tool | Version | Purpose |
|------|---------|---------|
| Java JDK | 8 or later | Java compilation |
| Apache Ant | 1.10+ | Build automation |
| Git | Latest | Version control |

### Environment Setup

```powershell
# Set ANT_HOME (Windows)
$env:ANT_HOME = "C:\Java\apache-ant-1.10.18"
$env:PATH = "$env:ANT_HOME\bin;$env:PATH"

# Verify installation
ant -version
java -version
```

---

## 🏗 Build Targets

### Basic Compilation (Default)

Compiles core functionality without TornadoVM or test files:

```bash
ant
# or
ant compile
```

**Output:** 97-100 classes in `bin/` directory  
**Excludes:** TornadoVM files, GPU files, test files

### With Tests

Includes test files (requires JUnit JARs):

```bash
ant compile-with-tests
```

**Output:** All classes including tests in `bin/` directory  
**Requires:** `jars/junit*.jar` and `jars/hamcrest*.jar`

### Full Compilation

Compiles ALL source files including TornadoVM:

```bash
ant compile-full
```

**Output:** Complete project compilation  
**Requires:** TornadoVM JARs in `jars/` directory

### Clean Build

Remove all build artifacts:

```bash
ant clean
```

### Show Help

Display available targets:

```bash
ant help
```

---

## 🔧 Build Process

### Step 1: Clean Previous Builds

```bash
ant clean
```

This removes the `bin/` directory and `build.log`.

### Step 2: Compile Main Source

```bash
ant compile
```

**What happens:**
1. Builds classpath from `jars/` directory
2. Compiles `ijaux/` package (utilities)
3. Compiles `dsp/` package (DSP interfaces and CPU implementation)
4. Compiles `dsp/gpu/cuda/` package (JCuda utilities)
5. Compiles `activeSegmentation/` package (main application)

**Expected output:**
```
[echo] ========================================
[echo]   Active Segmentation Build (Ant)
[echo] ========================================
[echo] [1/2] Building classpath...
[echo] [2/2] Compiling source files (excluding TornadoVM)...
[javac] Compiling 17 source files to bin
[javac] Compiling 9 source files to bin
[javac] Compiling 2 source files to bin
[javac] Compiling 72 source files to bin
[echo]   BUILD SUCCESSFUL
```

### Step 3: Verify Build

Check compiled classes:

```powershell
Get-ChildItem bin -Recurse -Filter "*.class" | Measure-Object | Select-Object -ExpandProperty Count
```

Should return ~97-100 classes.

---

## 🐛 Troubleshooting

### Issue: ANT_HOME not set

**Symptom:** `ant : The term 'ant' is not recognized`

**Solution:**
```powershell
$env:ANT_HOME = "C:\Java\apache-ant-1.10.18"
$env:PATH = "$env:ANT_HOME\bin;$env:PATH"
```

### Issue: Java version mismatch

**Symptom:** `Unsupported class file major version`

**Solution:** Ensure Java 8 or compatible version:
```bash
java -version
```

### Issue: Missing JAR dependencies

**Symptom:** `package xxx does not exist`

**Solution:** Verify all JARs are in `jars/` directory:
```powershell
Get-ChildItem jars -Recurse -Filter "*.jar"
```

Required JARs:
- `imagej.jar`
- `weka.jar`
- `sqlite-jdbc.jar`
- `jcuda-*.jar` (in `jars/jcuda/`)

### Issue: TornadoVM compilation fails

**Symptom:** `package uk.ac.manchester.tornado does not exist`

**Solution:** This is expected. TornadoVM is optional. Use default build:
```bash
ant compile  # Excludes TornadoVM by default
```

Or add TornadoVM JARs to `jars/` and use:
```bash
ant compile-full
```

### Issue: File separator errors on Windows

**Symptom:** `Invalid path or file not found`

**Solution:** Ensure code uses `File.separator`:
```java
// ✅ Correct
String path = filterPath + File.separator + filename;

// ❌ Wrong
String path = filterPath + "/" + filename;
```

### Issue: Connection leaks in database code

**Symptom:** `Too many open connections` or `Database locked`

**Solution:** Ensure try-finally pattern:
```java
Connection conn = db.getConnection();
try {
    // Use connection
} finally {
    db.returnConnection(conn);  // Always in finally block
}
```

---

## 📦 Creating Distributable JAR

### Option 1: Using ActSeg.jardesc (Eclipse)

1. Right-click `ActSeg.jardesc` in Eclipse
2. Select **Create JAR**
3. JAR exported to configured location

### Option 2: Manual JAR Creation

```bash
cd bin
jar cf ActiveSegmentation.jar .
```

### Option 3: Ant JAR Target (if defined)

```bash
ant jar
```

---

## 🧪 Post-Build Validation

### Test Basic Functionality

1. Copy JAR to ImageJ `plugins/` directory
2. Launch ImageJ
3. Verify **Plugins → Active Segmentation** appears

### Run Unit Tests

```bash
ant compile-with-tests
java -cp "bin;jars/*" test.RunTests
```

### Check Database Initialization

```java
// Test SQLite connection
activeSegmentation.DbManager db = new activeSegmentation.DbManager("test.db");
java.sql.Connection conn = db.getConnection();
System.out.println("Database connected: " + (conn != null));
db.returnConnection(conn);
db.close();
```

---

## 📊 Build Statistics

### Typical Build Output

| Component | Classes | Description |
|-----------|---------|-------------|
| ijaux | 17 | ImageJ utilities |
| dsp | 9 | DSP interfaces and CPU |
| dsp/gpu/cuda | 2 | CUDA utilities |
| activeSegmentation | 72 | Main application |
| **Total** | **100** | Core functionality |

### Build Time

- **Clean build:** ~5-10 seconds
- **Incremental build:** ~2-5 seconds

---

## 🔍 Build Configuration Files

| File | Purpose |
|------|---------|
| `build.xml` | Ant build configuration |
| `build.ps1` | PowerShell build script (alternative) |
| `ActSeg.jardesc` | Eclipse JAR export descriptor |
| `.classpath` | Eclipse classpath configuration |
| `plugins.config` | ImageJ plugin registration |

---

## 📝 Common Build Commands

### Quick Build (Most Common)

```bash
ant clean compile
```

### Build with Tests

```bash
ant clean compile-with-tests
```

### Full Build with GPU Support

```bash
ant clean compile-full
```

### Just Clean

```bash
ant clean
```

### Check Build Status

```bash
ant help
```

---

## 🎓 Best Practices

### 1. Always Clean Before Major Changes

```bash
ant clean
ant compile
```

### 2. Verify Dependencies Before Full Build

```powershell
# Check TornadoVM JARs
Test-Path "jars\tornadovm.jar"

# Check JCuda JARs
Get-ChildItem "jars\jcuda" -Filter "*.jar"
```

### 3. Use Incremental Builds During Development

```bash
ant compile  # Faster than clean compile
```

### 4. Test After Each Build

```bash
# Copy to ImageJ
Copy-Item bin\*.jar "C:\Program Files\ImageJ\plugins\"

# Restart ImageJ and test
```

### 5. Keep Build Logs

```bash
ant compile > build.log 2>&1
```

---

## 🚀 Advanced: Custom Build Profiles

### CPU-Only Build

```xml
<!-- In build.xml, modify fileset to exclude GPU files -->
<exclude name="**/gpu/**"/>
<exclude name="**/tornado/**"/>
```

### Debug Build

```xml
<!-- Enable debug symbols -->
<javac debug="true" debuglevel="lines,vars,source" ...>
```

### Optimized Build

```xml
<!-- Enable optimizations -->
<javac optimize="true" ...>
```

---

## 📚 Related Documentation

- [AGENTS.md](../AGENTS.md) - AI assistant guidelines
- [README.md](../README.md) - Project overview
- [build.xml](../build.xml) - Build configuration
- `src/dsp/tornado/IdeSetup.md` - TornadoVM setup guide

---

## ✅ Checklist

Before considering build successful:

- [ ] `ant clean compile` completes without errors
- [ ] ~100 classes compiled in `bin/`
- [ ] No missing dependency errors
- [ ] JAR can be loaded by ImageJ
- [ ] Active Segmentation menu appears in ImageJ
- [ ] Basic segmentation workflow functions
- [ ] Database connection works
- [ ] No connection leak warnings

---

*Last updated: December 2026*
