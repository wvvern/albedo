#ifndef ALBEDO_SKY_EQUIRECT_GLSL
#define ALBEDO_SKY_EQUIRECT_GLSL

#include <albedo:sky_layers.glsl>

// The sRGB color of a pixel of the equirectangular image at uv, or of a camera view when corner is not zero.
vec3 albedoEquirectPixel(vec2 uv, vec3 corner, ivec2 pixel) {
    float lon = uv.x * 2.0 * ALBEDO_PI;
    float el = radians(90.0 - uv.y * 180.0);
    bool view = dot(corner, corner) > 0.0;
    vec3 dir = view ? normalize(corner) : vec3(cos(el) * sin(lon), sin(el), -cos(el) * cos(lon));
    // The width of one pixel of the view, or of one texel at the horizon as the bake uses for its stars.
    float footprint = view ? max(length(dFdx(dir)), length(dFdy(dir))) : 2.0 * ALBEDO_PI * abs(dFdx(uv.x));
    return albedoEncode(albedoSky(dir, footprint), pixel);
}

#endif
