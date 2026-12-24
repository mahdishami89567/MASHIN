package com.example.engine

import android.opengl.GLES20

class LitShaderProgram {
    val programId: Int

    val uMvp: Int
    val uModel: Int
    val uColor: Int
    val uUseTexture: Int
    val uTexture: Int
    val uUseVertexColor: Int
    val uLightDir: Int
    val uLightColor: Int
    val uAmbientColor: Int
    val uGroundBounceColor: Int
    val uDent:Int
    val uEnv:Int
    val uBackdrop:Int
    val uCameraPos: Int
    val uSpecularStrength: Int
    val uShininess: Int
    val uMetallic: Int
    val uEmissive: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int
    val uAlpha: Int
    val uHeadlightPos: Int
    val uHeadlightDir: Int
    val uHeadlightOn: Int
    val uWetness: Int

    val aPos: Int
    val aNormal: Int
    val aUv: Int
    val aColor: Int

    init {
        val vs = """
            uniform float uDent;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            attribute vec3 aColor;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;
            varying vec3 vVertColor;
            void main() {
                vec3 local=aPos;
                float crush=uDent*smoothstep(1.28,1.95,aPos.z)*(0.7+0.3*cos(aPos.x*9.0));
                local.z-=0.28*crush;
                local.y+=0.085*crush*sin(14.0*aPos.x);
                vec4 worldPos = uModel * vec4(local, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv;
                vVertColor = aColor;
                gl_Position = uMvp * vec4(local, 1.0);
            }
        """.trimIndent()

        val fs = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uEnv;
            uniform float uBackdrop;
            vec2 pano(vec3 d){
                return vec2(0.5+atan(d.z,d.x)*0.15915494,0.5-asin(clamp(d.y,-1.0,1.0))*0.31831);
            }
            uniform vec3 uColor;
            uniform float uUseTexture;
            uniform sampler2D uTexture;
            uniform float uUseVertexColor;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uGroundBounceColor;
            uniform vec3 uCameraPos;
            uniform float uSpecularStrength;
            uniform float uShininess;
            uniform float uMetallic;
            uniform vec3 uEmissive;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform float uAlpha;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform float uHeadlightOn;
            uniform float uWetness;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;
            varying vec3 vVertColor;

            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                if(uBackdrop>0.5){
                    vec2 uv=pano(-V);
                    if(uBackdrop<1.5) uv.y=clamp(uv.y-0.032,0.002,0.473);
                    vec3 backdrop=texture2D(uEnv,uv).rgb;
                    if(uBackdrop<1.5) backdrop=mix(backdrop*min(vec3(1.15),uFogColor*vec3(1.62,1.34,1.12)),uFogColor,0.16+0.56*uWetness);
                    if(uBackdrop>1.5)backdrop*=vec3(0.48,0.52,0.59);
                    gl_FragColor=vec4(backdrop,1.0);
                    return;
                }
                vec3 L = normalize(uLightDir);

                vec3 baseColor = uColor;
                float opacity = uAlpha;
                if (uUseVertexColor > 0.5) {
                    baseColor *= vVertColor;
                }
                if (uUseTexture > 0.5) {
                    vec4 texel = texture2D(uTexture, vUv);
                    baseColor *= texel.rgb;
                    opacity *= texel.a;
                }

                // Hemisphere ambient (sky top + warm asphalt bounce bottom)
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundBounceColor, uAmbientColor, hemi) * baseColor;

                // Directional sun/moon diffuse
                float ndl = max(dot(N, L), 0.0);
                vec3 diffuse = uLightColor * ndl * baseColor;

                // Blinn-Phong specular + wet road boost
                vec3 H = normalize(L + V);
                float effectiveSpec = uSpecularStrength + uWetness * (1.0 - step(0.1, abs(N.x) + abs(N.z))) * 0.55;
                float effectiveShine = max(uShininess, 4.0);
                float specPow = pow(max(dot(N, H), 0.0), effectiveShine);
                vec3 specTint = mix(vec3(1.0), baseColor, uMetallic);
                vec3 specular = uLightColor * specPow * effectiveSpec * specTint;

                // Analytic environment reflection: horizon, sky, ground and soft highlight bands.
                vec3 R = reflect(-V, N);
                float nv = clamp(dot(N, V), 0.0, 1.0);
                float fresnel = 0.055 + 0.945 * pow(1.0 - nv, 5.0);
                float sky = smoothstep(-0.08, 0.40, R.y);
                vec3 env = mix(uGroundBounceColor * 0.52, uAmbientColor * 1.25, sky);
                float horizon = exp(-abs(R.y - 0.10) * 13.0);
                float highlight = pow(max(dot(R, normalize(vec3(-0.52,0.63,0.57))),0.0),22.0);
                env += uLightColor * (horizon * 0.24 + highlight * 0.52);
                float gloss = clamp(uSpecularStrength, 0.0, 1.0);
                vec3 envTerm = env * gloss * (fresnel * 0.26 + 0.06 * uMetallic);
                if(effectiveSpec>0.35){
                    vec3 refl=texture2D(uEnv,pano(R)).rgb*min(vec3(1.1),uAmbientColor*2.1);
                    float coat=min(0.76,effectiveSpec*(0.12+0.18*uMetallic+0.54*fresnel));
                    ambient*=1.0-coat;
                    diffuse*=1.0-coat;
                    envTerm+=refl*coat*1.18;
                }
                diffuse *= 1.0 - uMetallic * 0.22;
                // Very subtle paint grain, only on glossy surfaces.
                float grain = fract(sin(dot(vWorldPos.xy + vWorldPos.z, vec2(12.9898,78.233))) * 4375.45);
                envTerm *= 0.985 + grain * 0.03;

                // Player headlight spot illumination on road & buildings
                vec3 headlightTerm = vec3(0.0);
                if (uHeadlightOn > 0.5) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float dist = length(toFrag);
                    if (dist < 42.0 && dist > 0.2) {
                        vec3 dirToFrag = toFrag / dist;
                        float cone = dot(dirToFrag, normalize(uHeadlightDir));
                        float spot = smoothstep(0.68, 0.94, cone);
                        float atten = (1.0 - dist / 42.0);
                        atten = atten * atten;
                        float hNdl = max(dot(N, -dirToFrag), 0.2);
                        headlightTerm = baseColor * vec3(1.0, 0.95, 0.82) * spot * atten * hNdl * 2.1;
                    }
                }

                vec3 col = ambient + diffuse + specular + envTerm + headlightTerm + (uShininess < 0.0 ? baseColor * uEmissive : uEmissive);

                // Atmospheric distance fog
                float camDist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
                col = mix(col, uFogColor, fogFactor * fogFactor * 0.85 + fogFactor * 0.15);

                gl_FragColor = vec4(col, opacity);
            }
        """.trimIndent()

        programId = compileAndLink(vs, fs)
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uUseTexture = GLES20.glGetUniformLocation(programId, "uUseTexture")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uUseVertexColor = GLES20.glGetUniformLocation(programId, "uUseVertexColor")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uAmbientColor = GLES20.glGetUniformLocation(programId, "uAmbientColor")
        uGroundBounceColor = GLES20.glGetUniformLocation(programId, "uGroundBounceColor")
        uDent = GLES20.glGetUniformLocation(programId,"uDent")
        uEnv = GLES20.glGetUniformLocation(programId,"uEnv")
        uBackdrop = GLES20.glGetUniformLocation(programId,"uBackdrop")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uSpecularStrength = GLES20.glGetUniformLocation(programId, "uSpecularStrength")
        uShininess = GLES20.glGetUniformLocation(programId, "uShininess")
        uMetallic = GLES20.glGetUniformLocation(programId, "uMetallic")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(programId, "uFogEnd")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        uHeadlightPos = GLES20.glGetUniformLocation(programId, "uHeadlightPos")
        uHeadlightDir = GLES20.glGetUniformLocation(programId, "uHeadlightDir")
        uHeadlightOn = GLES20.glGetUniformLocation(programId, "uHeadlightOn")
        uWetness = GLES20.glGetUniformLocation(programId, "uWetness")

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

class UnlitShaderProgram {
    val programId: Int
    val uMvp: Int
    val uColor: Int
    val uAlpha: Int
    val aPos: Int
    val aColor: Int

    init {
        val vs = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec3 aColor;
            varying vec3 vColor;
            void main() {
                vColor = aColor;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """.trimIndent()
        val fs = """
            precision mediump float;
            uniform vec3 uColor;
            uniform float uAlpha;
            varying vec3 vColor;
            void main() {
                gl_FragColor = vec4(uColor * vColor, uAlpha);
            }
        """.trimIndent()
        programId = compileAndLink(vs, fs)
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
    }
}

private fun compileAndLink(vsCode: String, fsCode: String): Int {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
    val program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vs)
    GLES20.glAttachShader(program, fs)
    GLES20.glLinkProgram(program)
    val linkStatus = IntArray(1)
    GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
    if (linkStatus[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(program)
        GLES20.glDeleteProgram(program)
        throw RuntimeException("GL program link failed: $log")
    }
    GLES20.glDeleteShader(vs)
    GLES20.glDeleteShader(fs)
    return program
}

private fun compileShader(type: Int, code: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, code)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(shader)
        GLES20.glDeleteShader(shader)
        throw RuntimeException("GL shader compile failed: $log")
    }
    return shader
}

fun rgbToFloats(rgb: Int): FloatArray = floatArrayOf(
    ((rgb shr 16) and 0xFF) / 255f,
    ((rgb shr 8) and 0xFF) / 255f,
    (rgb and 0xFF) / 255f,
)
