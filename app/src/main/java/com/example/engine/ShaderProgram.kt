package com.example.engine

import android.opengl.GLES20
import android.util.Log

/**
 * Upgraded OpenGL ES 2.0 shader suite supporting:
 *   mat 0 = matte / concrete / rubber / foliage
 *   mat 1 = glossy metallic clearcoat car paint (dual specular lobes + Fresnel sky reflection)
 *   mat 2 = emissive (headlights, taillights, neon, flames, gantry lights)
 *   mat 3 = reflective tinted glass canopy (strong mirror Fresnel + sun glint)
 *   mat 4 = polished chrome / alloy / brake rotors
 *   mat 5 = skyscraper glass curtain wall (procedural lit window grid)
 *   mat 6 = asphalt road surface (procedural fine aggregate grain + subtle sheen)
 */
class MainShaderProgram {
    val programId: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uLightDir: Int
    val uSkyColor: Int
    val uGroundColor: Int
    val uFogColor: Int
    val uFogNear: Int
    val uFogFar: Int
    val uCameraPos: Int
    val uGlowBoost: Int
    val uIsNight: Int

    val aPos: Int
    val aNormal: Int
    val aColor: Int
    val aMat: Int

    init {
        programId = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uSkyColor = GLES20.glGetUniformLocation(programId, "uSkyColor")
        uGroundColor = GLES20.glGetUniformLocation(programId, "uGroundColor")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogNear = GLES20.glGetUniformLocation(programId, "uFogNear")
        uFogFar = GLES20.glGetUniformLocation(programId, "uFogFar")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uGlowBoost = GLES20.glGetUniformLocation(programId, "uGlowBoost")
        uIsNight = GLES20.glGetUniformLocation(programId, "uIsNight")

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aMat = GLES20.glGetAttribLocation(programId, "aMat")
    }

    fun drawMesh(mesh: MeshData) {
        if (mesh.vertexCount == 0) return
        val stride = MeshData.STRIDE_BYTES
        mesh.buffer.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aPos)

        mesh.buffer.position(3)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aNormal)

        mesh.buffer.position(6)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aColor)

        mesh.buffer.position(10)
        GLES20.glVertexAttribPointer(aMat, 1, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aMat)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            attribute float aMat;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vMat;
            void main() {
                vec4 wp = uModelMatrix * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                vColor = aColor;
                vMat = aMat;
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogNear;
            uniform float uFogFar;
            uniform vec3 uCameraPos;
            uniform float uGlowBoost;
            uniform float uIsNight;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vMat;

            float hash2(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            void main() {
                vec3 n = normalize(vNormal);
                if (!gl_FrontFacing && vMat < 4.5) {
                    n = -n;
                }
                vec3 v = normalize(uCameraPos - vWorldPos);
                vec3 l = normalize(uLightDir);
                vec3 h = normalize(l + v);
                vec3 r = reflect(-v, n);

                float diff = max(dot(n, l), 0.0);
                float hemi = n.y * 0.5 + 0.5;
                vec3 amb = mix(uGroundColor, uSkyColor, hemi);

                vec3 rgb = vColor.rgb;
                if (vMat > 5.5) {
                    // Procedural textured asphalt with fine aggregate grain & subtle tire-lane sheen
                    float grain = hash2(floor(vWorldPos.xz * 2.4)) * 0.08 - 0.04;
                    float micro = hash2(floor(vWorldPos.xz * 9.0)) * 0.04 - 0.02;
                    float roadSpec = pow(max(dot(n, h), 0.0), 22.0) * (uIsNight > 0.5 ? 0.30 : 0.16);
                    float fresRoad = pow(1.0 - max(dot(n, v), 0.0), 4.0) * (uIsNight > 0.5 ? 0.25 : 0.08);
                    rgb = (rgb + vec3(grain + micro)) * (amb * 0.72 + diff * 0.70)
                        + uSkyColor * fresRoad
                        + vec3(1.0, 0.98, 0.92) * roadSpec;
                } else if (vMat > 4.5) {
                    // Skyscraper facade with procedural glowing window grid
                    vec2 cellUv = vec2(vWorldPos.x + vWorldPos.z, vWorldPos.y) * vec2(0.32, 0.26);
                    vec2 g = fract(cellUv);
                    vec2 id = floor(cellUv);
                    float winMask = step(0.16, g.x) * step(g.x, 0.84) * step(0.22, g.y) * step(g.y, 0.80);
                    float litRand = hash2(id);
                    float isSide = 1.0 - step(0.7, abs(n.y));
                    vec3 baseB = rgb * (amb * 0.72 + diff * 0.65);
                    if (isSide > 0.5 && winMask > 0.5) {
                        if (uIsNight > 0.5) {
                            float lit = step(0.45, litRand);
                            vec3 winCol = mix(vec3(0.10, 0.16, 0.28), mix(vec3(0.30, 0.88, 1.0), vec3(1.0, 0.84, 0.45), step(0.75, litRand)), lit);
                            rgb = mix(baseB, winCol * (1.1 + uGlowBoost * 0.5), 0.82);
                        } else {
                            // Sunny reflective glass windows
                            vec3 glass = mix(uGroundColor * 0.55, uSkyColor * 1.15, clamp(r.y * 0.8 + 0.4, 0.0, 1.0));
                            float warm = step(0.82, litRand) * 0.16;
                            rgb = mix(baseB, glass + vec3(warm, warm * 0.8, warm * 0.3), 0.68);
                        }
                    } else {
                        rgb = baseB;
                    }
                } else if (vMat > 3.5) {
                    // Polished chrome / machined alloy rim / brake rotor
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 2.4);
                    float spec = pow(max(dot(n, h), 0.0), 72.0);
                    vec3 envCol = mix(uGroundColor * 0.55, uSkyColor * 1.25, clamp(r.y * 0.65 + 0.45, 0.0, 1.0));
                    rgb = rgb * (amb * 0.45 + diff * 0.75) + envCol * (0.32 + fres * 0.45) + vec3(1.0) * spec * 1.15;
                } else if (vMat > 2.5) {
                    // Tinted reflective automotive glass canopy
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 2.6);
                    float spec = pow(max(dot(n, h), 0.0), 96.0);
                    vec3 skyRefl = mix(uGroundColor * 0.4, uSkyColor * 1.25, clamp(r.y * 0.85 + 0.45, 0.0, 1.0));
                    // Dark horizon reflection band for realistic car-showroom look
                    float horizon = 1.0 - smoothstep(0.0, 0.18, abs(r.y));
                    skyRefl += vec3(0.95, 0.98, 1.0) * horizon * 0.32;
                    rgb = mix(rgb * 0.38, skyRefl, 0.34 + fres * 0.58) + vec3(1.0) * spec * 1.1;
                } else if (vMat > 1.5) {
                    // Emissive lights, neon underglow, exhaust flames
                    rgb = rgb * (1.12 + uGlowBoost);
                } else if (vMat > 0.5) {
                    // Premium metallic clearcoat car paint (dual specular + sky horizon reflection!)
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 3.0);
                    float flakeSpec = pow(max(dot(n, h), 0.0), 18.0) * 0.36;
                    float clearCoat = pow(max(dot(n, h), 0.0), 96.0) * 1.05;
                    float backLight = max(dot(n, normalize(vec3(-l.x, 0.5, -l.z))), 0.0) * 0.28;
                    vec3 envRefl = mix(uGroundColor * 0.5, uSkyColor * 1.25, clamp(r.y * 0.8 + 0.42, 0.0, 1.0));
                    // Crisp studio highlight streak across curved bodywork
                    float band = smoothstep(0.32, 0.44, r.y) * (1.0 - smoothstep(0.46, 0.62, r.y));
                    vec3 basePaint = rgb * (amb * 0.64 + diff * 0.88 + backLight);
                    rgb = basePaint
                        + rgb * flakeSpec
                        + envRefl * (fres * 0.38 + band * 0.22)
                        + vec3(1.0, 0.99, 0.96) * clearCoat;
                } else {
                    // Matte concrete, rubber, grass
                    float spec = pow(max(dot(n, h), 0.0), 12.0) * 0.06;
                    rgb = rgb * (amb * 0.72 + diff * 0.70) + vec3(spec);
                }

                float dist = length(uCameraPos - vWorldPos);
                float fog = clamp((dist - uFogNear) / max(uFogFar - uFogNear, 1.0), 0.0, 1.0);
                float fogAmt = (vMat > 1.5 && vMat < 2.5) ? fog * 0.28 : fog;
                rgb = mix(rgb, uFogColor, fogAmt);

                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), vColor.a);
            }
        """
    }
}

class TexturedQuadShader {
    val programId: Int
    val uMvpMatrix: Int
    val uTexture: Int
    val uAlpha: Int
    val aPos: Int
    val aUv: Int

    init {
        programId = compileProgram(VERT, FRAG)
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
    }

    companion object {
        private const val VERT = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            precision mediump float;
            uniform sampler2D uTexture;
            uniform float uAlpha;
            varying vec2 vUv;
            void main() {
                vec4 c = texture2D(uTexture, vUv);
                gl_FragColor = vec4(c.rgb, c.a * uAlpha);
            }
        """
    }
}

/**
 * Lit, clearcoat-shaded OpenGL ES 2.0 shader with UV texture sampling so imported
 * .GLB car models display their real embedded paint, stripes, decals, lights, and wheels.
 */
class TexturedCarShaderProgram {
    val programId: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uLightDir: Int
    val uSkyColor: Int
    val uGroundColor: Int
    val uFogColor: Int
    val uFogNear: Int
    val uFogFar: Int
    val uCameraPos: Int
    val uGlowBoost: Int
    val uTexture: Int

    val aPos: Int
    val aNormal: Int
    val aColor: Int
    val aMat: Int
    val aUv: Int

    init {
        programId = compileProgram(VERT, FRAG)
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uSkyColor = GLES20.glGetUniformLocation(programId, "uSkyColor")
        uGroundColor = GLES20.glGetUniformLocation(programId, "uGroundColor")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogNear = GLES20.glGetUniformLocation(programId, "uFogNear")
        uFogFar = GLES20.glGetUniformLocation(programId, "uFogFar")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uGlowBoost = GLES20.glGetUniformLocation(programId, "uGlowBoost")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aMat = GLES20.glGetAttribLocation(programId, "aMat")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
    }

    fun drawTexturedMesh(mesh: MeshData, uvBuffer: java.nio.FloatBuffer, texId: Int) {
        if (mesh.vertexCount == 0 || texId == 0) return
        val stride = MeshData.STRIDE_BYTES
        mesh.buffer.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aPos)

        mesh.buffer.position(3)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aNormal)

        mesh.buffer.position(6)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aColor)

        mesh.buffer.position(10)
        GLES20.glVertexAttribPointer(aMat, 1, GLES20.GL_FLOAT, false, stride, mesh.buffer)
        GLES20.glEnableVertexAttribArray(aMat)

        uvBuffer.position(0)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, uvBuffer)
        GLES20.glEnableVertexAttribArray(aUv)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(uTexture, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    companion object {
        private const val VERT = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            attribute float aMat;
            attribute vec2 aUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vMat;
            varying vec2 vUv;
            void main() {
                vec4 wp = uModelMatrix * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModelMatrix) * aNormal);
                vColor = aColor;
                vMat = aMat;
                vUv = aUv;
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
            }
        """

        private const val FRAG = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogNear;
            uniform float uFogFar;
            uniform vec3 uCameraPos;
            uniform float uGlowBoost;
            uniform sampler2D uTexture;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying float vMat;
            varying vec2 vUv;
            void main() {
                vec4 tex = texture2D(uTexture, vUv);
                vec3 rgb = tex.rgb * vColor.rgb;
                float alpha = tex.a * vColor.a;

                vec3 n = normalize(vNormal);
                if (!gl_FrontFacing) n = -n;
                vec3 v = normalize(uCameraPos - vWorldPos);
                vec3 l = normalize(uLightDir);
                vec3 h = normalize(l + v);
                vec3 r = reflect(-v, n);

                float diff = max(dot(n, l), 0.0);
                float hemi = n.y * 0.5 + 0.5;
                vec3 amb = mix(uGroundColor, uSkyColor, hemi);

                if (vMat > 3.5) {
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 2.4);
                    float spec = pow(max(dot(n, h), 0.0), 64.0);
                    vec3 envCol = mix(uGroundColor * 0.6, uSkyColor * 1.25, clamp(r.y * 0.65 + 0.45, 0.0, 1.0));
                    rgb = rgb * (amb * 0.55 + diff * 0.78) + envCol * (0.28 + fres * 0.42) + vec3(1.0) * spec * 1.0;
                } else if (vMat > 2.5) {
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 2.6);
                    float spec = pow(max(dot(n, h), 0.0), 90.0);
                    vec3 skyRefl = mix(uGroundColor * 0.45, uSkyColor * 1.2, clamp(r.y * 0.85 + 0.45, 0.0, 1.0));
                    rgb = mix(rgb * 0.48, skyRefl, 0.28 + fres * 0.52) + vec3(1.0) * spec * 0.95;
                } else if (vMat > 1.5) {
                    rgb = rgb * (1.10 + uGlowBoost * 0.85);
                } else if (vMat > 0.5) {
                    float fres = pow(1.0 - max(dot(n, v), 0.0), 3.0);
                    float flakeSpec = pow(max(dot(n, h), 0.0), 20.0) * 0.30;
                    float clearCoat = pow(max(dot(n, h), 0.0), 88.0) * 0.90;
                    float backLight = max(dot(n, normalize(vec3(-l.x, 0.5, -l.z))), 0.0) * 0.28;
                    vec3 envRefl = mix(uGroundColor * 0.55, uSkyColor * 1.2, clamp(r.y * 0.8 + 0.42, 0.0, 1.0));
                    rgb = rgb * (amb * 0.74 + diff * 0.86 + backLight)
                        + rgb * flakeSpec
                        + envRefl * (fres * 0.30)
                        + vec3(1.0, 0.99, 0.96) * clearCoat;
                } else {
                    float spec = pow(max(dot(n, h), 0.0), 12.0) * 0.08;
                    rgb = rgb * (amb * 0.78 + diff * 0.74) + vec3(spec);
                }

                float dist = length(uCameraPos - vWorldPos);
                float fog = clamp((dist - uFogNear) / max(uFogFar - uFogNear, 1.0), 0.0, 1.0);
                rgb = mix(rgb, uFogColor, (vMat > 1.5 && vMat < 2.5) ? fog * 0.28 : fog);

                gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), alpha);
            }
        """
    }
}

fun compileProgram(vertSrc: String, fragSrc: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vs)
    GLES20.glAttachShader(program, fs)
    GLES20.glLinkProgram(program)
    val status = IntArray(1)
    GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        Log.e("RaceShader", "Program link failed: ${GLES20.glGetProgramInfoLog(program)}")
    }
    return program
}

private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        Log.e("RaceShader", "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
    }
    return shader
}
