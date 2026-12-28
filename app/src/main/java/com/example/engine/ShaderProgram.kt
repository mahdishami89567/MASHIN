package com.example.engine

import android.opengl.GLES20

class LitShaderProgram(studio:Boolean=false,compact:Boolean=false) {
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
            uniform sampler2D uDetail, uMirror, uShadows;
            uniform vec2 uPixel;
            uniform vec4 uFx;
            uniform float uSurface, uClock;
            uniform mat4 uSunVP;
            vec3 film(vec3 c){
                vec3 x=max(c,vec3(0.0));
                x=x*(x*.78+.22);
                return sqrt(clamp(x*(2.51*x+.03)/(x*(2.43*x+.59)+.14),0.,1.));
            }
            float sunMask(vec3 p){
                vec3 q=(uSunVP*vec4(p,1.)).xyz*.5+.5;
                float edge=max(abs(q.x-.5),abs(q.y-.5));
                if(edge>.499||q.z<0.||q.z>1.)return 1.;
                float o=0.;
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                    vec2 t=texture2D(uShadows,q.xy+vec2(float(i),float(j))*.00115).rg;
                    o+=step(dot(t,vec2(1.,1./255.))+.0028,q.z);
                }
                return 1.-o*.093*(1.-smoothstep(.38,.49,edge));
            }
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
                if(uSurface<-.5){
                    float z=gl_FragCoord.z;
                    float low=fract(z*255.);
                    gl_FragColor=vec4(z-low/255.,low,0.,1.);return;
                }
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                if(uBackdrop>0.5){
                    vec2 uv=pano(-V);
                    if(uBackdrop<1.5) uv.y=clamp(uv.y-0.032,0.002,0.473);
                    vec3 backdrop=texture2D(uEnv,uv).rgb;
                    if(uBackdrop<1.5) backdrop=mix(backdrop*min(vec3(1.15),uFogColor*vec3(1.62,1.34,1.12)),uFogColor,0.16+0.56*uWetness);
                    if(uBackdrop>1.5)backdrop*=vec3(0.48,0.52,0.59);
                    if(uFx.x>.5){
                        float alignment=max(dot(-V,normalize(uLightDir)),0.);
                        backdrop=mix(backdrop,vec3(1.,.53,.25),.43*exp(-abs(V.y)*5.));
                        backdrop+=vec3(1.,.59,.26)*(.55*pow(alignment,16.)+2.4*smoothstep(.9993,.99992,alignment));
                        backdrop=film(backdrop);
                    }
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

                float distEye=length(uCameraPos-vWorldPos);
                float pool=0.,rough=.85,ao=1.;
                vec2 ripple=vec2(0.);
                vec2 world=vWorldPos.xz;
                if(uSurface==1.||uSurface==2.){
                    vec4 pebble=texture2D(uDetail,world*.39);
                    float patchiness=texture2D(uDetail,world*.046).a;
                    float speck=pebble.b-.5;
                    if(uSurface==1.){
                        baseColor=mix(baseColor,vec3(.39,.31,.20),smoothstep(.3,.78,patchiness)*.78);
                        baseColor*=.82+.36*pebble.a+.53*speck;
                    }else{
                        float moisture=texture2D(uDetail,world*vec2(.072,.044)).a;
                        pool=smoothstep(.54,.62,moisture+.08*speck)*min(1.,uWetness*1.4);
                        rough=mix(.88,.065,pool);
                        baseColor*=(.92+.51*speck+.28*(patchiness-.4))*(1.-pool*.43);
                        if(pool>.01 && distEye<42.){
                            vec2 grid=world*1.45;
                            vec2 q=fract(grid)-.5;
                            float seed=texture2D(uDetail,(floor(grid)+.5)/256.).b;
                            float age=fract(uClock*1.65+seed*19.);
                            float ring=length(q)-age*.45;
                            ripple=q*(1.-age)*exp(-abs(ring)*53.)*.058;
                        }
                        N=normalize(N+vec3(speck,.0,pebble.a-.5)*rough*.13+vec3(ripple.x,0.,ripple.y));
                    }
                }
                if(uSurface==3.){
                    vec3 T=normalize(cross(abs(N.y)>.93?vec3(1.,0.,0.):vec3(0.,1.,0.),N));
                    vec3 B=cross(N,T);
                    vec2 coord=vec2(dot(vWorldPos,T),dot(vWorldPos,B));
                    vec4 rock=texture2D(uDetail,coord*.095);
                    vec2 slope=(rock.rg-.5)*1.8;
                    N=normalize(N+T*slope.x+B*slope.y);
                    baseColor*=.68+.5*rock.a+.25*(rock.b-.5)-.23*length(slope);
                    ao=.55+.45*smoothstep(0.,2.,vWorldPos.y);
                }
                if(uSurface==4.){
                    vec2 uv=fract(vUv*4.);
                    vec2 windowUV=(uv-vec2(.5,.515625))/vec2(.625,.59375);
                    ao=.52+.48*smoothstep(.1,1.85,vWorldPos.y);
                    if(max(abs(windowUV.x),abs(windowUV.y))<.5){
                        vec3 ray=vec3(dot(-V,vec3(N.z,0.,-N.x)),V.y,max(.01,dot(N,V)));
                        vec3 hit=(.5*sign(ray)-vec3(windowUV,0.))/(ray+vec3(.0001));
                        vec3 room=vec3(windowUV,0.)+ray*min(min(hit.x,hit.y),hit.z);
                        float side=step(.498,max(abs(room.x),abs(room.y)));
                        baseColor*=.96-.29*side-.24*step(.34,abs(room.x));
                        if(uFogColor.b<.2&&baseColor.r>.32)baseColor*=2.75;
                    }else{
                        vec2 brick=vec2(dot(vWorldPos,vec3(N.z,0.,-N.x))*2.4,vWorldPos.y*5.6);
                        brick.x+=.5*mod(floor(brick.y),2.);
                        vec2 gap=abs(fract(brick)-.5);
                        float grout=smoothstep(.436,.495,max(gap.x,gap.y));
                        float grit=texture2D(uDetail,brick*.024).b;
                        baseColor*=1.-(.19*grout+.15*(grit-.5))*(1.-smoothstep(8.,30.,distEye));
                    }
                }
                if(uSurface==5. && distEye<25. && abs(N.y)<.9){
                    vec2 st=vec2(dot(vWorldPos,vec3(N.z,0.,-N.x)),vWorldPos.y);
                    vec4 patina=texture2D(uDetail,st*vec2(.18,.065));
                    float rust=smoothstep(.64,.78,patina.a)*(1.-smoothstep(.1,1.7,st.y));
                    baseColor=mix(baseColor,vec3(.38,.145,.055),rust*.72);
                    baseColor*=1.-.19*smoothstep(.77,.87,texture2D(uDetail,st*vec2(.03,.55)).b);
                }
                // Hemisphere ambient (sky top + warm asphalt bounce bottom)
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundBounceColor, uAmbientColor, hemi) * baseColor;

                // Directional sun/moon diffuse
                float ndl = max(dot(N, L), 0.0);
                vec3 diffuse = uLightColor * ndl * baseColor;

                // Blinn-Phong specular + wet road boost
                vec3 H = normalize(L + V);
                float effectiveSpec = uSurface==2.?mix(.09,.82,1.-rough):uSpecularStrength;
                float effectiveShine = uSurface==2.?mix(124.,6.,rough):max(uShininess,4.);
                // GGX microfacet specular: shininess maps to roughness, so paint
                // and glass get a tight sun glint plus a soft shoulder instead
                // of the old uniform Blinn-Phong blob.
                float rough2 = clamp(2.0 / (effectiveShine + 2.0), 0.015, 0.85);
                float ndh = max(dot(N, H), 0.0);
                float ggxDenom = ndh * ndh * (rough2 - 1.0) + 1.0;
                float ggx = rough2 / max(3.14159 * ggxDenom * ggxDenom, 1e-4);
                float ndv = max(dot(N, V), 0.001);
                float ndl2 = max(dot(N, L), 0.001);
                float vis = 0.5 / max(ndl2 * sqrt(rough2 + (1.0 - rough2) * ndv * ndv)
                    + ndv * sqrt(rough2 + (1.0 - rough2) * ndl2 * ndl2), 1e-4);
                vec3 specTint = mix(vec3(1.0), baseColor, uMetallic);
                vec3 specular = uLightColor * ggx * vis * ndl * effectiveSpec * specTint * 3.14159;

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
                if(uMetallic>.2 && uShininess>=45.){
                    float varnish=.04+.96*pow(1.-nv,5.);
                    diffuse*=1.-varnish;
                    envTerm+=varnish*(.32*env+uLightColor*pow(max(dot(H,N),0.),220.)*4.);
                }
                ambient*=ao;
                // Contact grounding: darken ambient low on the bodywork so cars
                // sit on the road instead of floating above their shadow quad.
                if(uSurface==0.)ambient*=0.62+0.38*smoothstep(0.02,0.85,vWorldPos.y);
                if(uFx.y>.5 && uSurface>0. && distEye<65.){
                    float light=sunMask(vWorldPos+N*.045);
                    diffuse*=light;specular*=light;ambient*=.71+.29*light;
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

                if(uFx.w>.5 && uSurface>0. && (uSurface==3. || uFx.x>.5 || uWetness>.1)){
                    float scattering=0., shafts=0.;
                    float reach=min(distEye,180.);
                    for(int k=0;k<5;k++){
                        vec3 sampleP=uCameraPos-V*reach*(float(k)+.5)*.2;
                        float density=texture2D(uDetail,sampleP.xz*.009+uClock*.0007).a;
                        float haze=density*exp(-.052*max(0.,sampleP.y))*.2;
                        scattering+=haze;
                        if(uFx.y>.5){
                            vec3 uvz=(uSunVP*vec4(sampleP,1.)).xyz*.5+.5;
                            vec2 depth=texture2D(uShadows,uvz.xy).rg;
                            float visible=step(uvz.z,dot(depth,vec2(1.,1./255.))+.001);
                            shafts+=haze*visible*(1.-smoothstep(.42,.5,max(abs(uvz.x-.5),abs(uvz.y-.5))));
                        }
                    }
                    float ray=pow(max(dot(-V,L),0.),18.);
                    float mist=1.-exp(-scattering*reach*(uSurface==3.?.015:.005));
                    col=mix(col,uFogColor+uLightColor*ray*1.55,mist);
                    col+=uLightColor*shafts*ray*min(reach*.014,.73);
                }
                if(uSurface==2. && pool>.01 && uFx.z>.5){
                    vec2 coord=gl_FragCoord.xy*uPixel+ripple+(N.xz*.012);
                    vec4 reflected=texture2D(uMirror,coord);
                    col=mix(col,reflected.rgb,pool*reflected.a*(.54+.42*fresnel));
                }
                if(uSurface==6.){
                    float width=.055+.42*vUv.y;
                    float r=abs(vUv.x-.5)/width;
                    opacity*=exp(-r*r*3.)*(1.-smoothstep(.02,1.,vUv.y));
                }
                if(uSurface==7.)opacity*=1.-smoothstep(.08,.5,length(vUv-.5));
                if(uSurface==8.)opacity*=1.-smoothstep(0.,.5,abs(vUv.y-.5));
                if(uFx.w>.5){
                    col*=mix(vec3(.94,.995,1.075),vec3(1.055,1.01,.925),smoothstep(.15,.78,col.r));
                    col=film(col)+(grain-.5)*.009;
                }
                gl_FragColor = vec4(col, opacity);
            }
        """.trimIndent()

        // Eliminate world-only sampling paths on the garage program at compile time.
        // A small two-sampler program for CPU rasterizers and low texture budgets.
        val mobile="""
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexture,uEnv;
            uniform vec3 uColor,uCameraPos,uLightDir,uLightColor,uAmbientColor,uGroundBounceColor;
            uniform vec3 uFogColor,uHeadlightPos,uHeadlightDir,uEmissive;
            uniform float uUseTexture,uUseVertexColor,uBackdrop,uSpecularStrength,uShininess,uMetallic;
            uniform float uFogStart,uFogEnd,uHeadlightOn,uWetness,uAlpha,uSurface;
            varying vec3 vWorldPos,vWorldNormal,vVertColor;
            varying vec2 vUv;
            vec2 pano(vec3 d){
                return vec2(.5+atan(d.z,d.x)*.15915494,.5-asin(clamp(d.y,-1.,1.))*.31831);
            }
            void main(){
                vec3 ray=uCameraPos-vWorldPos;
                vec3 V=normalize(ray);
                if(uBackdrop>.5){
                    vec2 coord=pano(-V);
                    if(uBackdrop<1.5)coord.y=clamp(coord.y-.032,.002,.473);
                    vec3 bg=texture2D(uEnv,coord).rgb;
                    if(uBackdrop>1.5)bg*=vec3(.48,.52,.59);
                    else bg=mix(bg*min(vec3(1.1),uFogColor*1.4),uFogColor,.24+.34*uWetness);
                    gl_FragColor=vec4(bg,1.);return;
                }
                vec3 N=normalize(vWorldNormal);
                vec3 L=normalize(uLightDir);
                vec4 tex=vec4(1.);
                if(uUseTexture>.5)tex=texture2D(uTexture,vUv);
                vec3 base=tex.rgb*uColor*mix(vec3(1.),vVertColor,uUseVertexColor);
                float rough=0.;
                if(uSurface==2.||uSurface==1.){
                    vec2 p=vWorldPos.xz;
                    float patchiness=.5+.27*sin(.87*p.x+.63*p.y)+.23*cos(p.y*1.95-p.x*.87);
                    rough=uWetness*smoothstep(.54,.7,patchiness);
                    base*=.91+.16*patchiness-.28*rough;
                }
                float ao=uSurface==4.?.55+.45*smoothstep(.1,2.,vWorldPos.y):1.;
                vec3 sky=mix(uGroundBounceColor,uAmbientColor,N.y*.5+.5);
                vec3 lit=base*(sky*ao+uLightColor*max(0.,dot(N,L)));
                vec3 R=reflect(-V,N);
                float rim=1.-max(0.,dot(N,V));
                float gloss=uSurface==2.?(.09+.6*rough):uSpecularStrength;
                float shine=pow(max(0.,dot(R,L)),max(4.,uShininess*.6));
                float fres=.055+.945*pow(rim,5.);
                lit+=gloss*(shine+2.6*pow(max(0.,dot(R,L)),220.))*uLightColor*mix(vec3(1.),base,uMetallic);
                if(gloss>.34){
                    vec3 env=texture2D(uEnv,pano(R)).rgb*min(vec3(1.08),uAmbientColor*2.15);
                    lit=mix(lit,env,min(.72,gloss*(.10+.16*uMetallic+.85*fres)));
                }
                if(uSurface==0.)lit*=0.80+0.20*smoothstep(0.02,0.85,vWorldPos.y);
                if(uHeadlightOn>.5){
                    vec3 delta=vWorldPos-uHeadlightPos;
                    float cone=smoothstep(.68,.94,dot(normalize(delta),normalize(uHeadlightDir)));
                    float fall=max(0.,1.-length(delta)/42.);
                    lit+=base*vec3(1.,.95,.82)*cone*fall*fall*1.45;
                }
                lit+=uShininess<0.?base*uEmissive:uEmissive;
                float fog=smoothstep(uFogStart,uFogEnd,length(ray));
                gl_FragColor=vec4(mix(lit,uFogColor,fog),tex.a*uAlpha);
            }
        """.trimIndent()
        val source=if(compact)mobile else if(studio) fs.replace("uniform float uSurface, uClock;",
            "const float uSurface=0.0; const float uClock=0.0;") else fs
        programId = compileAndLink(vs, source)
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

internal fun compileAndLink(vsCode: String, fsCode: String): Int {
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
