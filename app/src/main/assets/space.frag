#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
float h(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
float fb(vec2 p){float a=0.,w=.5;for(int i=0;i<4;i++){a+=w*n(p);p=mat2(1.6,1.2,-1.2,1.6)*p;w*=.5;}return a;}
vec3 pal(float x){return .5+.5*cos(6.283*(x+vec3(0.,.33,.67)));}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
void main(){
vec2 uv=(gl_FragCoord.xy-.5*res)/res.y;
vec2 p=uv+tilt*.10+vec2(sin(t*.12),cos(t*.09))*.035;
float r=length(p),a=atan(p.y,p.x);
float epoch=t*.018+colorShift;
vec3 cold=pal(epoch+.58),hot=pal(epoch+.12);
vec2 q=p*4.+vec2(sin(t*.035),cos(t*.028));
float f=fb(q),g=fb(q*1.7+f*2.);
float cloud=pow(max(0.,g-.23),2.3);
float filament=exp(-abs(f-.48)*17.);
vec3 c=vec3(.001,.002,.006)+cloud*mix(cold,hot,smoothstep(.3,.7,f))*2.2;
c+=cold*filament*cloud*.65;
vec2 gal=rot(.5+sin(t*.025)*.3)*(p-vec2(.12*sin(t*.06),.15*cos(t*.05)));
gal.y*=2.2;float gr=length(gal),ga=atan(gal.y,gal.x);
float arms=pow(.5+.5*cos(ga*2.-log(gr+.015)*5.+t*.08),5.);
c+=mix(cold,vec3(1.,.66,.25),exp(-gr*9.))*arms*exp(-gr*4.)*(.25+g)*.65;
c+=vec3(1.,.68,.32)*exp(-gr*25.)*.85;
for(int j=0;j<6;j++){
float k=float(j),phase=t*.10+k/6.,z=1.-fract(phase),seed=floor(phase)+k*37.;
float scale=18.*(z+.07);vec2 st=p*scale;vec2 id=floor(st),f2=fract(st)-.5;
float v=h(id+seed);vec2 d=f2-(vec2(h(id+seed+8.),h(id+seed+17.))-.5)*.8;
vec2 dir=normalize(p+vec2(.0001));float tail=.018+warp*.035+(1.-z)*.055;
d-=dir*clamp(dot(d,dir),0.,tail);
float size=mix(160.,600.,v);float star=exp(-dot(d,d)*size);
float fade=smoothstep(.02,.15,z)*(1.-smoothstep(.85,1.,z));
c+=star*fade*step(1.-density*.38,v)*mix(vec3(.48,.68,1.),vec3(1.,.78,.45),h(id+seed+3.))*2.;
}
for(int j=0;j<3;j++){
float k=float(j),phase=t*.018+k/3.,z=1.-fract(phase),seed=floor(phase)+k*19.;
float angle=h(vec2(seed,2.))*6.283;
vec2 center=vec2(cos(angle)*.34,sin(angle)*.53)*(1.2-z);
float radius=.025/(z+.065);
vec2 d=(p-center)/radius;float len=length(d);
float fade=smoothstep(.015,.10,z)*(1.-smoothstep(.85,1.,z));
float type=h(vec2(seed,5.));
vec2 ring=rot(angle*.25)*d;float rr=length(vec2(ring.x,ring.y*3.5));
float ringMask=smoothstep(1.28,1.4,rr)*(1.-smoothstep(2.1,2.25,rr))*step(.52,type);
vec3 ringCol=vec3(.75,.55,.31)*(.4+.6*pow(.5+.5*sin(rr*70.),2.));
if(len<1.){
vec3 normal=vec3(d,sqrt(max(0.,1.-len*len)));
float light=max(.015,dot(normal,normalize(vec3(-.65,.45,.55))));
vec2 tex=vec2(atan(normal.x,normal.z),asin(normal.y));
float terrain=fb(tex*5.+vec2(seed,t*.025));
vec3 base;
if(type<.33){base=mix(vec3(.015,.12,.32),vec3(.12,.48,.21),smoothstep(.42,.49,terrain));base=mix(base,vec3(.8,.88,1.),smoothstep(.59,.72,fb(tex*9.+seed)));}
else if(type<.66){base=mix(vec3(.20,.07,.025),vec3(.95,.65,.32),.5+.5*sin(tex.y*24.+terrain*7.));}
else{base=mix(vec3(.12,.20,.35),vec3(.65,.85,.98),terrain);}
vec3 planet=base*light*1.5+vec3(.13,.35,.8)*pow(len,12.)*(.15+light);
c=mix(c,planet,fade);
if(ring.y<0.)c=mix(c,ringCol,ringMask*fade*.75);
}else{c+=vec3(.07,.20,.55)*exp(-(len-1.)*24.)*fade;c+=ringCol*ringMask*fade*.55;}
}
for(int j=0;j<5;j++){
float k=float(j),phase=t*.09+k/5.,z=1.-fract(phase),seed=floor(phase)+k*31.;
vec2 center=(vec2(h(vec2(seed,4.)),h(vec2(seed,5.)))-.5)*(1.4-z);
vec2 d=rot(t*.3+seed)*(p-center)/(.006/(z+.04));float len=length(d);
float edge=.78+.12*sin(atan(d.y,d.x)*5.+seed)+.08*sin(atan(d.y,d.x)*9.);
if(len<edge){float fade=smoothstep(.02,.12,z)*(1.-smoothstep(.85,1.,z));c=mix(c,vec3(.22,.16,.12)*(.2+fb(d*7.+seed))*(1.2-d.x*.6),fade);}
}
float comet=fract(t*.035);vec2 cp=vec2(-.65+comet*1.3,.32-comet*.55);
vec2 cd=p-cp;vec2 axis=normalize(vec2(1.3,-.55));float along=dot(cd,axis);float perp=length(cd-axis*along);
c+=vec3(.4,.8,1.)*exp(-perp*perp*16000.)*exp(-abs(along)*22.)*step(along,0.)*.65;
c+=vec3(.7,.9,1.)*exp(-dot(cd,cd)*30000.)*2.;
c+=cold*warp*.012*exp(-r*3.);
c*=1.-.28*smoothstep(.15,.65,r);
frag=vec4(1.-exp(-c*(.25+bright*1.8)),1.);
}