#ifndef ALBEDO_CHROMA_FETCH_GLSL
#define ALBEDO_CHROMA_FETCH_GLSL

#if __VERSION__ >= 130
#ifdef ALBEDO_PLAIN_UNIFORMS
uniform int ChromaLevel;
#define ALBEDO_FETCH(s) texelFetch(s, ivec2(gl_FragCoord.xy), ChromaLevel)
#else
#define ALBEDO_FETCH(s) texelFetch(s, ivec2(gl_FragCoord.xy), 0)
#endif
#else
uniform vec2 ChromaSize;
#define ALBEDO_FETCH(s) texture2D(s, gl_FragCoord.xy / ChromaSize)
#endif

#endif
