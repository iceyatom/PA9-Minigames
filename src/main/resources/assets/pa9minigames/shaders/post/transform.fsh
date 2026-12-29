#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

// How much of the picture is shown around its center: -1 mirrors an axis, 0.5 makes it twice as big.
layout(std140) uniform TransformConfig {
    vec2 Scale;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main(){
    fragColor = vec4(texture(InSampler, (texCoord - 0.5) * Scale + 0.5).rgb, 1.0);
}
