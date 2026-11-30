#version 120

// 1.12.2：顶点直接用固定管线的属性，Tessellator 按 POSITION_TEX_COLOR 喂进来就行，矩阵也取固定管线当前的。

varying vec2 texCoord0;
varying vec4 vertexColor;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    texCoord0 = gl_MultiTexCoord0.st;
    vertexColor = gl_Color;
}
