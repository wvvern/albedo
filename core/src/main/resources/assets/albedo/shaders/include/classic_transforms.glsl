#ifndef ALBEDO_CLASSIC_TRANSFORMS_GLSL
#define ALBEDO_CLASSIC_TRANSFORMS_GLSL

#ifdef ALBEDO_TRANSFORM_BLOCKS
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
#endif

#endif
