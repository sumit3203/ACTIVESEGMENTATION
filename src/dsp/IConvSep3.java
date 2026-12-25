package dsp;

import ij.process.FloatProcessor;

/**
 * Interface for separable 3-pass convolution operations.
 * Used by filters requiring second-derivative computations (Hessian, Laplacian, etc.)
 */
public interface IConvSep3 {
    /**
     * Separable 3-pass convolution computing gradients and Laplacians.
     * @param src source image
     * @param kernx smoothing kernel (X direction)
     * @param kern_diff1 first-derivative kernel
     * @param kern_diff2 second-derivative kernel
     * @param gradx output gradient in X
     * @param grady output gradient in Y
     * @param lap_xx output Laplacian XX
     * @param lap_yy output Laplacian YY
     * @param lap_xy output Laplacian XY
     */
    void convolveSep3(FloatProcessor src, float[] kernx, float[] kern_diff1, float[] kern_diff2,
                      FloatProcessor gradx, FloatProcessor grady, FloatProcessor lap_xx, 
                      FloatProcessor lap_yy, FloatProcessor lap_xy);
}
