#ifndef ALBEDO_CLASSIC_FRAGMENT_GLSL
#define ALBEDO_CLASSIC_FRAGMENT_GLSL

#if __VERSION__ >= 150
out vec4 fragColor;
#define ALBEDO_FRAG_COLOR fragColor
#else
#define ALBEDO_FRAG_COLOR gl_FragColor
#endif

#if __VERSION__ >= 130
#define ALBEDO_IN in
#else
#define ALBEDO_IN varying
#endif

#endif
