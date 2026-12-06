#version 150

#moj_import <fog.glsl>

// The Wild Hunt's dead (Limbus draws allies under Wild Hunt with a grayscale filter, its status icon a dark silhouette
// rimmed in violet): the texture turned to grey, darkened a little, a violet cast creeping into the shadows; half see-through.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) {
        discard;
    }
    float g = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    g = pow(g, 1.15) * 0.92;
    vec3 grey = vec3(g);
    vec3 violet = vec3(0.42, 0.28, 0.62) * (g * 0.9 + 0.08);
    vec3 col = mix(violet, grey, smoothstep(0.08, 0.55, g));
    // see-through, as the hunt's dead are (a little more where it's dark, so their silhouette stays)
    vec4 color = vec4(col, mix(0.62, 0.45, smoothstep(0.1, 0.7, g))) * vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
