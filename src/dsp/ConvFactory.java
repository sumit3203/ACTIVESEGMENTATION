package dsp;

import ij.IJ;

/**
 * Factory for creating convolution implementations.
 * Supports CPU (always available), GPU via CUDA (optional), and TornadoVM (optional).
 * 
 * When TornadoVM, CUDA, or CPU/GPU classes are not available, the factory gracefully 
 * falls back to available implementations. This allows the core Active Segmentation 
 * functionality to work without GPU acceleration dependencies.
 */
public class ConvFactory {

    // The three possible engines
    public enum Backend { CPU, GPU, TORNADO }

    // User's selection mode for backend selection
    public enum BackendMode { AUTO, FORCE_CPU, FORCE_GPU }

    private static Backend backend = Backend.CPU;
    private static BackendMode mode = BackendMode.AUTO;

    // GPU instance (loaded via reflection when available)
    private static Object gpuInstance = null;
    private static Class<?> gpuClass = null;
    
    // TornadoVM instance (loaded via reflection when available)
    private static Object tornadoInstance = null;
    private static Class<?> tornadoClass = null;
    
    // CPU instance class (loaded via reflection)
    private static Class<?> cpuClass = null;
    
    // Flags to track availability
    private static boolean tornadoVmAvailable = checkTornadoVmAvailability();
    private static boolean cudaAvailable = checkCudaAvailability();
    private static boolean cpuAvailable = checkCpuAvailability();

    /**
     * Check if TornadoVM is available at runtime.
     * This uses reflection to avoid hard dependencies on TornadoVM classes.
     */
    private static boolean checkTornadoVmAvailability() {
        try {
            // Try to load TornadoVM runtime class
            Class<?> runtimeClass = Class.forName("uk.ac.manchester.tornado.api.runtime.TornadoRuntimeProvider");
            // Try to get the runtime to verify it's properly initialized
            runtimeClass.getMethod("getTornadoRuntime").invoke(null);
            return true;
        } catch (ClassNotFoundException e) {
            // TornadoVM not in classpath - this is expected in basic builds
            return false;
        } catch (Exception e) {
            // TornadoVM present but not properly initialized (e.g., missing devices)
            return false;
        }
    }

    /**
     * Check if CUDA is available at runtime.
     * This uses reflection to avoid hard dependencies on JCuda classes.
     */
    private static boolean checkCudaAvailability() {
        try {
            // Try to load JCuda class
            Class.forName("jcuda.JCuda");
            return true;
        } catch (ClassNotFoundException e) {
            // JCuda not in classpath
            return false;
        }
    }

    /**
     * Check if CPU implementation is available.
     * This uses reflection to avoid hard dependencies on Conv class.
     */
    private static boolean checkCpuAvailability() {
        try {
            // Try ConvStub first (lightweight implementation without dependencies)
            cpuClass = Class.forName("dsp.cpu.ConvStub");
            return true;
        } catch (ClassNotFoundException e) {
            // Try full Conv implementation if available
            try {
                cpuClass = Class.forName("dsp.cpu.Conv");
                return true;
            } catch (ClassNotFoundException e2) {
                // Neither CPU implementation found
                return false;
            }
        }
    }

    /**
     * Check if GPU is available (either via TornadoVM or CUDA).
     * Returns true if any GPU backend is available.
     */
    public static boolean isGpuAvailable() {
        // Check TornadoVM GPU availability
        if (tornadoVmAvailable) {
            try {
                Class<?> runtimeClass = Class.forName("uk.ac.manchester.tornado.api.runtime.TornadoRuntimeProvider");
                Object runtime = runtimeClass.getMethod("getTornadoRuntime").invoke(null);
                
                int numBackends = (Integer) runtime.getClass().getMethod("getNumBackends").invoke(runtime);
                for (int b = 0; b < numBackends; b++) {
                    Object backendObj = runtime.getClass().getMethod("getBackend", int.class).invoke(runtime, b);
                    int numDevices = (Integer) backendObj.getClass().getMethod("getNumDevices").invoke(backendObj);
                    for (int d = 0; d < numDevices; d++) {
                        Object dev = backendObj.getClass().getMethod("getDevice", int.class).invoke(backendObj, d);
                        String deviceType = (String) dev.getClass().getMethod("getDeviceType").invoke(dev);
                        if ("GPU".equals(deviceType)) {
                            return true;
                        }
                    }
                }
            } catch (Exception e) {
                // TornadoVM check failed - GPU not available via TornadoVM
            }
        }
        
        // Check CUDA GPU availability
        if (cudaAvailable) {
            return true;
        }
        
        return false;
    }

    /**
     * Decides the target backend type (CPU or GPU) based on the user's mode
     * and, for AUTO, runtime GPU availability.
     */
    private static Backend decideBackend() {
        switch (mode) {
            case FORCE_CPU:
                return Backend.CPU;
            case FORCE_GPU:
                if (!isGpuAvailable()) {
                    IJ.log("GPU was explicitly selected but no usable GPU device is available. Falling back to CPU.");
                    return Backend.CPU;
                }
                return Backend.TORNADO; // Prefer TornadoVM for GPU if available
            case AUTO:
            default:
                return isGpuAvailable() ? Backend.TORNADO : Backend.CPU;
        }
    }

    /**
     * Creates a convolution implementation based on the current mode.
     * Falls back gracefully if the preferred backend is not available.
     */
    public static IConv createConv() {
        IJ.log("ConvFactory.createConv() called, mode=" + mode + ", tornadoVmAvailable=" + tornadoVmAvailable + ", cudaAvailable=" + cudaAvailable + ", cpuAvailable=" + cpuAvailable);

        Backend wanted = decideBackend();
        
        // Try to create the requested backend
        switch (wanted) {
            case TORNADO:
                if (tornadoVmAvailable && tornadoInstance == null) {
                    try {
                        // Load TornadoVM implementation via reflection
                        if (tornadoClass == null) {
                            tornadoClass = Class.forName("dsp.tornado.ConvTornado");
                        }
                        tornadoInstance = tornadoClass.getDeclaredConstructor().newInstance();
                        backend = Backend.TORNADO;
                        IJ.log("Created TornadoVM backend");
                        return (IConv) tornadoInstance;
                    } catch (Exception e) {
                        IJ.log("Failed to create TornadoVM backend: " + e.getMessage() + ", falling back to CPU");
                        tornadoVmAvailable = false; // Mark as unavailable for future calls
                    }
                }
                // Fall through to CPU if TornadoVM failed
                
            case GPU:
                // Try CUDA GPU implementation
                if (cudaAvailable) {
                    try {
                        if (gpuInstance == null) {
                            if (gpuClass == null) {
                                gpuClass = Class.forName("dsp.gpu.ConvGpu");
                            }
                            gpuInstance = gpuClass.getDeclaredConstructor().newInstance();
                        }
                        backend = Backend.GPU;
                        IJ.log("Created GPU (CUDA) backend");
                        return (IConv) gpuInstance;
                    } catch (Exception e) {
                        IJ.log("Failed to create GPU backend: " + e.getMessage() + ", falling back to CPU");
                        // Fall through to CPU
                    }
                }
                
            case CPU:
            default:
                if (cpuAvailable) {
                    try {
                        if (cpuClass == null) {
                            cpuClass = Class.forName("dsp.cpu.Conv");
                        }
                        backend = Backend.CPU;
                        IJ.log("Using CPU backend");
                        return (IConv) cpuClass.getDeclaredConstructor().newInstance();
                    } catch (Exception e) {
                        IJ.log("Failed to create CPU backend: " + e.getMessage());
                    }
                }
                
                // Ultimate fallback - should never happen
                IJ.log("ERROR: No backend available! This is a critical error.");
                throw new RuntimeException("No convolution backend available");
        }
    }

    /**
     * Creates a convolution implementation for the application.
         * Returns IConvSep3 interface for separable 3-pass convolution.
         */
        public static IConvSep3 createConvApplication() {
            return (IConvSep3) createConv();
        }
    
        /**
         * Creates a convolution implementation with structure tensor support.
         * Returns IConvStruct interface for structure tensor operations.
     */
        public static IConvStruct createConvStruct() {
            return (IConvStruct) createConv();
    }

    public static void setBackend(Backend b) {
        backend = b;
        // Reset instances when backend is changed manually
        if (b != Backend.TORNADO) {
            tornadoInstance = null;
        }
        if (b != Backend.GPU) {
            gpuInstance = null;
        }
    }

    public static Backend getBackend() {
        return backend;
    }

    // Mode setters for auto-selection
    public static void setMode(BackendMode m) { 
        mode = m;
        // Reset instances when mode changes
        if (m != BackendMode.FORCE_GPU) {
            gpuInstance = null;
            tornadoInstance = null;
        }
    }
    
    public static BackendMode getMode() { return mode; }

    /**
     * Cleanup all backend instances.
     * Safely handles cases where backends may not be initialized.
     */
    public static void cleanup() {
        if (gpuInstance != null) {
            try {
                gpuInstance.getClass().getMethod("cleanup").invoke(gpuInstance);
            } catch (Exception e) {
                IJ.log("Error cleaning up GPU instance: " + e.getMessage());
            }
            gpuInstance = null;
        }
        
        if (tornadoInstance != null && tornadoClass != null) {
            try {
                tornadoClass.getMethod("cleanup").invoke(tornadoInstance);
            } catch (Exception e) {
                IJ.log("Error cleaning up TornadoVM instance: " + e.getMessage());
            }
            tornadoInstance = null;
        }
    }

    // Adapter: keep existing setUseGPU callers working, mapped to modes.
    public static void setUseGPU(boolean useGPU) {
        mode = useGPU ? BackendMode.FORCE_GPU : BackendMode.AUTO;
        backend = useGPU ? Backend.TORNADO : Backend.CPU;
        // Reset instances
        gpuInstance = null;
        tornadoInstance = null;
    }

    public static boolean isUsingGPU() {
        return backend != Backend.CPU;
    }
    
    /**
     * Check if TornadoVM is available in the current environment.
     * Useful for conditional logic based on TornadoVM availability.
     */
    public static boolean isTornadoVmAvailable() {
        return tornadoVmAvailable;
    }
    
    /**
     * Check if CUDA is available in the current environment.
     * Useful for conditional logic based on CUDA availability.
     */
    public static boolean isCudaAvailable() {
        return cudaAvailable;
    }
    
    /**
     * Check if CPU implementation is available.
     * Useful for conditional logic based on CPU availability.
     */
    public static boolean isCpuAvailable() {
        return cpuAvailable;
    }
}