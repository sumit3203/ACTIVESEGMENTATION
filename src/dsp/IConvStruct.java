package dsp;

import ij.process.FloatProcessor;

/**
 * Interface for structure tensor convolution operations.
 * Used by Gradient and Structure Tensor filters.
 */
public interface IConvStruct {
    /**
     * Compute structure tensor gradients.
     * @param src source image
     * @param kernx smoothing kernel
     * @param kern_diff1 derivative kernel
     * @param gradx output gradient in X
     * @param grady output gradient in Y
     */
    void convolveStructGrad(FloatProcessor src, float[] kernx, float[] kern_diff1,
                            FloatProcessor gradx, FloatProcessor grady);
    
    /**
     * Smooth structure tensor components.
     * @param kernx smoothing kernel
     * @param kern_diff1 derivative kernel
     * @param gx2 output smoothed Gx
     * @param gy2 output smoothed Gy
     * @param gxy output smoothed Gxy
     */
    void convolveStructSmooth(float[] kernx, float[] kern_diff1,
                              FloatProcessor gx2, FloatProcessor gy2, FloatProcessor gxy);
}
