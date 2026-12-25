#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
float h(vec2 p){vec3 s=fract(p.xyx*vec3(.1031,.103,.0973));s+=dot(s,s.yzx+33.33);return fract((s.x+s.y)*s.z);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
float fb(vec2 p){float a=0.,w=.5;for(int i=0;i<6;i++){a+=w*n(p);p=mat2(1.6,1.2,-1.2,1.6)*p;w*=.5;}return a;}
vec3 pal(float x){return .5+.5*cos(6.283*(x+vec3(0.,.33,.67)));}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}


float dust(vec2 p){
 vec2 id=floor(p),d=fract(p)-.5;
 float v=h(id);
 d-=(vec2(h(id+5.),h(id+31.))-.5)*.76;
 float s=.048+.044*v;
 return exp(-dot(d,d)/(s*s))*v*v;
}
void main(){
 vec2 uv=(gl_FragCoord.xy-.5*res)/res.y;
 float jump=smoothstep(0.,11.,warp);
 vec2 drift=vec2(sin(.054*t),cos(.042*t))*.038+tilt*.055;
 vec2 p=uv+drift;
 float r=length(p);
 vec2 q=rot(.64)*p*4.3+vec2(t*.032,.16*sin(t*.074));
 float a=fb(q+3.1);
 float b=fb(q*2.5+vec2(a,-a)*2.6);
 float w=q.y+.34*sin(q.x*1.7)+1.8*(a-.5)+.63*(b-.46);
 float core=exp(-abs(w)*2.3);
 float lace=fb(q*7.+b*3.);
 float fog=core*(.28+b*1.6)*(.26+lace);
 float shade=smoothstep(.24,.62,lace+.2*(b-.5));
 vec3 blue=mix(vec3(.065,.27,1.),vec3(.66,.08,.85),.5+.5*sin(6.283*colorShift-1.5+t*.046+q.x*1.7));
 vec3 c=vec3(.002,.004,.015)+blue*(.035+fog*.59)*(.17+.83*shade);
 c+=vec3(.37,.78,1.)*pow(fog,3.)*shade*.48;
 c+=vec3(.86,.38,.26)*exp(-abs(w-.14)*10.)*shade*lace*.38;
 c*=.26+.74*smoothstep(.005,.14,abs(w+.16*lace));
 vec2 gal=rot(-.67)*(p-vec2(.071*sin(.07*t),.235+.065*cos(t*.046)));
 gal.y*=2.35;
 float gr=length(gal);
 float arm=.5+.5*cos(2.*atan(gal.y,gal.x)-5.5*log(gr+.009)+lace*2.7+t*.055);
 c+=exp(-gr*13.)*(vec3(.41,.43,1.)*arm*arm*(.23+lace)+vec3(1.6,.92,.52)*exp(-gr*48.)*1.8);
 c+=density*(.14+core*.95)*vec3(.85,.84,1.)*(dust(p*203.)+.6*dust(p*357.));
 for(int j=0;j<6;j++){
  float k=float(j),phase=t*.068+k/6.,z=1.-fract(phase);
  float sc=65.*(z+.052);
  vec2 st=(p+drift*.25*(1.-z))*sc;
  vec2 id=floor(st)+vec2(k*73.,floor(phase)*17.);
  float v=h(id);
  if(v>=density*.42)continue;
  vec2 d=fract(st)-.5-(vec2(h(id+7.),h(id+22.))-.5)*.53;
  vec2 dir=p/max(.0001,r);
  d-=dir*clamp(dot(d,dir),-min(.21,r*(.08+jump*1.65)),0.);
  float sz=.009+.022*h(id+32.)+.000005*sc;
  float dist=dot(d,d)/(sz*sz);
  float fade=smoothstep(.055,.24,z)*(1.-smoothstep(.8,1.,z));
  vec3 hue=mix(vec3(.48,.72,1.),vec3(1.,.79,.56),h(id+9.));
  float flare=exp(-min(abs(d.x),abs(d.y))*190.-length(d)*22.)*step(.96,h(id+42.));
  c+=hue*fade*(2.8*exp(-dist)+.19*exp(-dist*.065)+flare);
 }
 if(jump>.001){
  float ray=n(vec2(atan(p.y,p.x)*157.,1.+t*.03));
  c+=vec3(.22,.53,1.)*jump*(pow(ray,9.)*2.2*smoothstep(.025,.31,r)+.11/(.13+r*8.));
 }
 c*=1.-.33*smoothstep(.23,.65,r);
 frag=vec4(1.-exp(-c*(.22+bright*1.95))+(h(gl_FragCoord.xy)-.5)/255.,1.);
}