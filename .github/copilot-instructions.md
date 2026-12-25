# Copilot Instructions for Active Segmentation

## Build, Test, and Lint Commands

### Building the Project
This is an Eclipse-based Java project. Build the plugin JAR using:
- **Eclipse**: Right-click `ActSeg.jardesc` → **Export → JAR file**
- **Manual compilation**: Use `javac` with all JARs from `jars/` on the classpath

```bash
# Example manual build (requires all dependencies in jars/)
javac -cp "jars/ij.jar:jars/weka.jar:jars/*" -d bin src/**/*.java
```

### Running Tests
Test classes are located in `src/test/`. Run individual tests:

```bash
# Run a specific test class
java -cp "src:jars/*" test.TestFilter

# Run SQLite tests
java -cp "src:jars/*" test.SQLiteTest

# Run FFT processing tests
java -cp "src:jars/*" test.FFTProcTest
```

### Running the Application
```bash
# Standalone mode with ImageJ
java -cp "src:jars/*" Active_Segmentation_ <plugins_directory>
```

## High-Level Architecture

### Core Components

**Entry Point**: [`Active_Segmentation_.java`](C:/Github/ACTIVESEGMENTATION/src/Active_Segmentation_.java)
- Implements ImageJ's `PlugIn` interface
- Launches `CreateOpenProjectGUI` on startup
- Supports standalone mode via `main()` method

**Project Management**: [`ProjectManager`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/prj/ProjectManager.java)
- Handles project creation, loading, and saving (JSON via Jackson)
- Manages directory structure: filters, features, learning data, evaluation results
- Supports version migration for project files

**Feature Extraction Pipeline**:
1. **Filters** (`src/activeSegmentation/filter/`): Extract spatial/texture features
   - Gaussian filters, LoG, Hessian, Ridge, FFT-based filters
   - Each implements [`IFilter`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/IFilter.java)
   - Annotated with `@AFilter` for automatic discovery

2. **Moments** (`src/activeSegmentation/moment/`): Statistical/moments-based features
   - Zernike, Legendre, Haralick texture moments
   - Implement [`IMoment<T>`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/IMoment.java)
   - Used for classification (not segmentation)

3. **Digital Signal Processing** (`src/dsp/`):
   - Multi-scale convolution engine with CPU/GPU/TornadoVM backends
   - [`ConvFactory`](C:/Github/ACTIVESEGMENTATION/src/dsp/ConvFactory.java) handles backend selection
   - GPU requires TornadoVM with `--enable-preview` flag

**Machine Learning** (`src/activeSegmentation/learning/`):
- Wraps Weka classifiers via [`WekaClassifier`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/learning/weka/WekaClassifier.java)
- Supports Random Forest, SVM (SMO), and other Weka algorithms
- Feature selection methods: CFS, ChiSq, FCBF, GainRatio, InfoGain, PCA

**Data Persistence**:
- SQLite databases for feature model (`featuremodel.dbs`)
- JSON for project metadata (`.json` files)
- Jackson for serialization/deserialization

**GUI Layer** (`src/activeSegmentation/gui/`):
- Swing-based panels for each workflow stage
- [`SessionGUI`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/gui/SessionGUI.java): Main interaction window
- [`FeaturePanel`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/gui/FeaturePanel.java), [`LearningPanel`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/gui/LearningPanel.java), etc.

### Workflow Architecture

**Segmentation Workflow**:
1. Load image → 2. Draw ROIs for ground truth → 3. Select filters → 4. Train classifier → 5. Segment

**Classification Workflow**:
1. Load image set → 2. Label images → 3. Extract moment features → 4. Train classifier → 5. Classify

## Key Conventions

### Plugin Architecture
- New filters are auto-discovered via `@AFilter` annotation
- Filters loaded from plugin path at runtime
- Use `FilterType.SEGM` for segmentation, `FilterType.CLASSIF` for classification

### Filter Implementation Pattern
```java
@AFilter(key="UNIQUE_KEY", value="Display Name", type=SEGM, help = "help.html")
public class MyFilter_ implements IFilter {
    @AFilterField(key="PARAM_KEY", value="Parameter Name")
    public int param = Prefs.getInt("PARAM_KEY", defaultValue);
    
    @Override
    public void applyFilter(ImageProcessor image, String path, List<Roi> roiList) {
        // Process image, save output to path
    }
}
```

### Naming Conventions
- Filter classes end with `_` suffix (e.g., `Gauss2D_Filter_`)
- Follows ImageJ plugin naming convention
- Keys are uppercase with underscores (e.g., `GAUSS`, `SIGMA`)

### Database Schema
- SQLite used for feature model persistence
- Database files: `featuremodel.dbs`, `dbfeatures.db`
- Managed via [`DbManager`](C:/Github/ACTIVESEGMENTATION/src/activeSegmentation/DbManager.java)

### GPU/Acceleration Setup
For TornadoVM GPU acceleration:
```bash
--enable-preview
--module-path "<TORNADOVM_HOME>/share/java/tornado"
--add-modules ALL-SYSTEM,tornado.runtime,tornado.annotation,tornado.drivers.common,tornado.drivers.opencl
--add-opens java.base/java.lang=ALL-UNNAMED
--add-opens java.base/java.nio=ALL-UNNAMED
```
See [`IdeSetup.md`](C:/Github/ACTIVESEGMENTATION/src/dsp/tornado/IdeSetup.md) for complete IDE configuration.

### Project Structure
```
src/
├── Active_Segmentation_.java  # Main entry point
├── activeSegmentation/        # Core package
│   ├── filter/               # Feature extraction filters
│   ├── learning/             # ML classifiers and feature selection
│   ├── moment/               # Moment-based feature extractors
│   ├── gui/                  # Swing UI components
│   ├── prj/                  # Project management
│   ├── session/              # Session state management
│   └── evaluation/           # Metrics and ROC curves
├── dsp/                      # Digital signal processing
│   ├── cpu/                  # CPU convolution
│   ├── gpu/                  # GPU (CUDA) convolution
│   └── tornado/              # TornadoVM acceleration
├── ijaux/                    # ImageJ utilities
│   ├── moments/              # Zernike moment calculations
│   ├── parallel/             # Fork-join parallelism
│   └── scale/                # Multi-scale processing
└── test/                     # Test classes
```

### Dependencies
Key JARs in `jars/`:
- `ij.jar` - ImageJ core
- `weka.jar` - Machine learning library
- `sqlite-jdbc-3.36.0.3.jar` - SQLite database
- `jackson-*` - JSON serialization
- `jcudnn-10.0.0.jar`, `jcublas-10.0.0.jar` - CUDA support
- `javafx-*` - JavaFX for web views

### ImageJ Integration
- Uses `ij.IJ`, `ij.ImagePlus`, `ij.process.ImageProcessor`
- ROI-based processing via `ij.gui.Roi`
- Preferences via `ij.Prefs`
- Plugin registration in `plugins.config`
