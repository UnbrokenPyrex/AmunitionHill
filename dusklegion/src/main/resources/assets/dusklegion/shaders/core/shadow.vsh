#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

// Dusk Legion: a creature drawn as a shadow of itself. Same inputs as vanilla's entity shaders.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform int FogShape;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;
out float shading;
out float rim;

void main() {
    vec4 viewPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * viewPos;

    vertexDistance = fog_distance(ModelViewMat, IViewRotMat * Position, FogShape);
    vertexColor = Color;
    shading = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0)).r;
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
    overlayColor = texelFetch(Sampler1, UV1, 0);
    texCoord0 = UV0;

    // edges turned away from the eye catch a dusk-violet light
    float nl = length(Normal);
    vec3 n = nl > 0.001 ? normalize(mat3(ModelViewMat) * Normal) : vec3(0.0, 0.0, 1.0);
    float vl = length(viewPos.xyz);
    vec3 v = vl > 0.001 ? -viewPos.xyz / vl : vec3(0.0, 0.0, 1.0);
    rim = pow(1.0 - clamp(abs(dot(n, v)), 0.0, 1.0), 2.0);
}
