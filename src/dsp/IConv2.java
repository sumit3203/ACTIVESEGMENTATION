package dsp;

/**
 * Combined interface for all advanced convolution operations.
 * @deprecated Use IConvSep3 and IConvStruct instead for better modularity.
 */
@Deprecated
public interface IConv2 extends IConvSep3, IConvStruct {
    // This interface now combines IConvSep3 and IConvStruct for backward compatibility
}

