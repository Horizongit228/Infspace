#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);}
float fbm(vec2 p){float a=0.,w=.5;for(int i=0;i<4;i++){a+=w*noise(p);p=mat2(1.6,1.2,-1.2,1.6)*p;w*=.5;}return a;}
vec3 palette(float v){return .5+.5*cos(6.283*(v+vec3(.0,.33,.67)));}
void main(){
vec2 uv=(gl_FragCoord.xy-.5*res)/res.y;uv+=tilt*.10;
float n=fbm(uv*5.+vec2(sin(t*.04),cos(t*.03)));
float cloud=pow(max(0.,n-.24),2.);
vec3 c=vec3(.003,.004,.012)+cloud*palette(colorShift+.58+n*.22)*.65;
float a=atan(uv.y,uv.x),r=length(uv);
float spiral=pow(.5+.5*sin(a*2.-log(r+.02)*4.+t*.08),6.);
c+=palette(colorShift+.12)*spiral*exp(-r*7.)*.12;
for(int j=0;j<7;j++){
float k=float(j);float z=fract(k/7.-t*.085);float layer=floor(k/7.-t*.085);
vec2 q=uv*(12.+z*85.);vec2 id=floor(q);vec2 f=fract(q)-.5;
float h=hash(id+vec2(k*17.,layer*13.));
vec2 off=vec2(hash(id+9.+layer),hash(id+23.+layer))-.5;
vec2 d=f-off*.65;vec2 dir=normalize(uv+vec2(.0001));float trail=.08+warp*.028;
d-=dir*clamp(dot(d,dir),0.,trail);
float star=exp(-dot(d,d)*180.)*smoothstep(.0,.12,z)*(1.-z)*step(1.-density*.17,h);
c+=star*mix(vec3(.55,.7,1.),vec3(1.,.75,.45),h)*1.6;
}
for(int j=0;j<3;j++){
float k=float(j);float phase=t*.025+k/3.;float z=1.-fract(phase);float cycle=floor(phase)+k*11.;
vec2 center=vec2(hash(vec2(cycle,1.))-.5,hash(vec2(cycle,2.))-.5)*(.5+1.5*(1.-z));
float radius=.018/(z+.06);
vec2 p=(uv-center)/radius;float d=length(p);
float fade=smoothstep(.02,.12,z)*smoothstep(1.,.8,z);
if(d<1.){vec3 normal=vec3(p,sqrt(max(0.,1.-d*d)));float light=max(.025,dot(normal,normalize(vec3(-.6,.5,.7))));float terrain=fbm(p*5.+cycle);vec3 planet=palette(cycle*.13+terrain*.22);c=mix(c,planet*light+vec3(.12,.2,.4)*pow(d,9.),fade);}
else {float ring=length(vec2(p.x,p.y*3.));float mask=smoothstep(1.25,1.4,ring)*(1.-smoothstep(1.8,2.1,ring));c+=mask*fade*vec3(.28,.22,.14)*(.6+.4*sin(ring*55.));c+=exp(-(d-1.)*35.)*vec3(.07,.16,.35)*fade;}
}
for(int j=0;j<5;j++){float k=float(j);float phase=t*.11+k/5.;float z=1.-fract(phase);float seed=floor(phase)+k*31.;vec2 pos=(vec2(hash(vec2(seed,4.)),hash(vec2(seed,5.)))-.5)*(.7+2.*(1.-z));vec2 p=(uv-pos)/(.003/(z+.025));float d=length(p);float edge=.8+.15*sin(atan(p.y,p.x)*5.+seed);if(d<edge){float f=smoothstep(.01,.12,z);c=mix(c,vec3(.12,.1,.09)*(.3+noise(p*8.))*(1.3-p.x*.5),f);}}
frag=vec4(1.-exp(-c*(.2+bright*1.6)),1.);
}