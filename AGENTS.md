# AI Agent Guidelines - Active Segmentation

This document provides guidance for AI coding assistants (Copilot, Cursor, etc.) working on the Active Segmentation project.

## 🎯 Project Overview

**Active Segmentation** is an interactive image segmentation and classification plugin for ImageJ that combines:
- Machine learning classifiers (Weka: Random Forest, SVM)
- Geometric feature extraction (multi-scale signal processing)
- SQLite-based feature persistence

**Repository:** [sumit3203/ACTIVESEGMENTATION](https://github.com/sumit3203/ACTIVESEGMENTATION)

---

## 🏗 Architecture

### Core Packages

| Package | Purpose | Key Classes |
|---------|---------|-------------|
| `activeSegmentation/` | Main application logic | `SessionGUI`, `SessionManager`, `FeatureManager`, `DbManager` |
| `dsp/` | Digital signal processing | `ConvFactory`, `Conv`, `ConvTornado`, `IConv`, `IConvSep3`, `IConvStruct` |
| `activeSegmentation/filter/` | Image filters | `ALoG_Filter_`, `GaussK_Filter_`, `Hessian_Filter_`, `Gradient_Filter_` |
| `activeSegmentation/learning/` | ML integration | Weka-based classifiers |
| `activeSegmentation/moment/` | Moment features | Zernike moments, Hu moments |
| `ijaux/` | ImageJ utilities | Scale space, geometry utilities |

### Key Design Patterns

1. **Factory Pattern**: `ConvFactory` creates convolution implementations with runtime backend selection
2. **Strategy Pattern**: `IFilter`, `IMoment` interfaces for extensible filters and transforms
3. **Singleton Pattern**: `DbManager` for database connection pooling
4. **Plugin Pattern**: ImageJ plugin architecture with `plugins.config`

---

## 🔧 Convolution Backend System

### Interface Hierarchy

```
IConv (base interface)
├── IConvSep3 (separable 3-pass convolution)
│   └── convolveSep3()
└── IConvStruct (structure tensor operations)
    ├── convolveStructGrad()
    └── convolveStructSmooth()
```

### Implementations

| Class | Backend | Location | Status |
|-------|---------|----------|--------|
| `Conv` | CPU | `src/dsp/cpu/` | ✅ Primary implementation |
| `ConvTornado` | GPU (TornadoVM) | `src/dsp/tornado/` | ⚠️ Requires TornadoVM JARs |
| `ConvGpu` | GPU (CUDA/JCuda) | `src/dsp/gpu/` | ⚠️ Requires JCuda native libs |

### Backend Selection

```java
// ConvFactory uses reflection for optional backends
IConv conv = ConvFactory.createConv();           // Base interface
IConvSep3 conv2 = ConvFactory.createConvApplication(); // Sep3 operations
IConvStruct conv3 = ConvFactory.createConvStruct();    // Structure tensor
```

**Important:** TornadoVM and CUDA backends are **optional**. The system gracefully falls back to CPU if unavailable.

---

## 🗄 Database Architecture

### SQLite Management

**Class:** `DbManager` (src/activeSegmentation/DbManager.java)

**Key Features:**
- Connection pooling with validation
- Foreign keys enabled (`PRAGMA foreign_keys = ON`)
- Automatic reconnection on failure
- Max idle time: 5 minutes
- Connection timeout: 30 seconds

**Usage Pattern:**
```java
DbManager db = new DbManager(dbPath);
Connection conn = db.getConnection();
try {
    // Use connection
} finally {
    db.returnConnection(conn); // Always return in finally block
}
```

### Schema Overview

Two schemas exist (unclear relationship):
1. **SessionManager schema** - Main application
2. **Test schema** - Test files (may be legacy)

**Tables:** sessions, images, features, classifications, etc.

---

## 🏭 Build System

### Ant Build Configuration

**File:** `build.xml`

**Available Targets:**
```bash
ant                    # Compile main source (excludes TornadoVM/tests)
ant compile            # Same as above
ant clean              # Remove build output
ant compile-with-tests # Include test files (requires JUnit)
ant compile-full       # Compile ALL files (TornadoVM JARs required)
ant help               # Show available targets
```

**Build Output:** 97-100 classes compiled to `bin/` directory

### Build Constraints

- **Excluded by default:** TornadoVM files, GPU files, test files
- **Java version:** 1.8 (obsolete warnings expected)
- **Dependencies:** JARs in `jars/` and `jars/jcuda/`

### PowerShell Alternative

**File:** `build.ps1` - Iterative exclusion build script

---

## 📝 Code Conventions

### File Naming
- ImageJ plugins: `*_.java` (e.g., `ALoG_Filter_.java`)
- Interfaces: `I*` (e.g., `IFilter`, `IConv`)
- Test files: `*Test.java` or `Test*.java`

### Import Organization
1. Standard Java imports
2. Third-party (ImageJ, Weka)
3. Project-specific imports

### Cross-Platform Compatibility
- **Always use** `File.separator` for file paths
- **Never use** hardcoded `/` or `\`

### Database Operations
- **Always** use try-finally with `returnConnection()`
- **Never** leave connections open
- **Enable** foreign keys per-connection

---

## 🧪 Testing

### Test Location
- **Directory:** `src/test/`
- **TornadoVM tests:** Also in `src/test/` (moved from `src/dsp/tornado/tests/`)

### Test Files
- `ValidateStruct.java` - Structure tensor validation
- `ValidateSep3.java` - Separable 3-pass validation
- `ValidateConv2D.java` - 2D convolution validation
- `SQLiteTest.java` - Database tests
- `FFTProcTest.java` - FFT processing tests (requires JUnit)

### Running Tests
```bash
ant compile-with-tests
# Then run specific test classes via ImageJ or JUnit
```

---

## 🔍 Common Issues & Solutions

### Issue: TornadoVM compilation fails
**Solution:** TornadoVM is optional. Build excludes `src/dsp/tornado/` by default.

### Issue: JCuda native library not found
**Solution:** CUDA backend is optional. ConvGpu gracefully falls back or throws exception.

### Issue: SQLite foreign key constraints fail
**Solution:** Must call `PRAGMA foreign_keys = ON` after each connection (handled by DbManager).

### Issue: File path errors on Windows
**Solution:** Use `File.separator` instead of hardcoded `/`

### Issue: Connection leaks
**Solution:** Always use try-finally pattern with `returnConnection()`

---

## 📚 Key Interfaces

### Filter Interface
```java
public interface IFilter {
    void applyFilter(ImageProcessor image, String filterPath, List<Roi> roiList);
    // ... other methods
}
```

### Convolution Interfaces
```java
public interface IConv {
    void convolveFloat1D(FloatProcessor src, float[] kernel, int direction);
    // ... basic convolution methods
}

public interface IConvSep3 {
    void convolveSep3(FloatProcessor src, float[] kernx, float[] kern_diff1, 
                      float[] kern_diff2, FloatProcessor gradx, FloatProcessor grady,
                      FloatProcessor lap_xx, FloatProcessor lap_yy, FloatProcessor lap_xy);
}

public interface IConvStruct {
    void convolveStructGrad(FloatProcessor src, float[] kernx, float[] kern_diff1,
                            FloatProcessor gradx, FloatProcessor grady);
    void convolveStructSmooth(float[] kernx, float[] kern_diff1,
                              FloatProcessor gx2, FloatProcessor gy2, FloatProcessor gxy);
}
```

---

## 🚀 Development Workflow

### Making Changes

1. **Check build status:** `ant clean compile`
2. **Run tests:** `ant compile-with-tests`
3. **Test in ImageJ:** Copy JAR to `plugins/` directory
4. **Commit:** Use descriptive messages

### Adding New Filters

1. Implement `IFilter` interface
2. Add to `src/activeSegmentation/filter/`
3. Register in `plugins.config` if needed
4. Update build.xml if dependencies change

### Adding New Features

1. Implement `IFeature` interface
2. Add feature extraction logic
3. Update `FeatureManager` if needed
4. Test with SQLite persistence

---

## 📦 Dependencies

### Core Dependencies
- **ImageJ** - Image processing platform
- **Weka** - Machine learning (Random Forest, SVM, etc.)
- **SQLite JDBC** - Database persistence
- **JCuda** - GPU acceleration (optional)
- **TornadoVM** - GPU acceleration (optional, not in repo)

### JAR Locations
- `jars/` - Main dependencies
- `jars/jcuda/` - CUDA libraries
- `jars/tornado-stubs.jar` - TornadoVM stubs (for compilation)

---

## 🎓 Background Context

### Original Development
- **Institution:** Zuse Institute Berlin (ZIB)
- **Publication:** Vohra, S.K.; Prodanov, D. *Brain Sci.* 2021, 11, 1645
- **Purpose:** Biologist-friendly segmentation without deep learning expertise

### Current State (2026)
- Eclipse-based project structure
- Ant build system (added 2026)
- Connection pooling implemented (2026)
- Interface refactoring completed (2026)
- TornadoVM backend optional

---

## 📞 Support

- **Issues:** [GitHub Issues](https://github.com/sumit3203/ACTIVESEGMENTATION/issues)
- **Documentation:** See `docs/` directory
- **Code Examples:** Check existing filter implementations

---

*Last updated: December 2026*
