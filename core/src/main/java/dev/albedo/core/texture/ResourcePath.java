package dev.albedo.core.texture;

final class ResourcePath {
    private ResourcePath() {}

    static String strip(String location) {
        String s = location.substring(location.indexOf(':') + 1);
        if (s.startsWith("textures/")) s = s.substring("textures/".length());
        if (s.endsWith(".png")) s = s.substring(0, s.length() - 4);
        return s;
    }
}
