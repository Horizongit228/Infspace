#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
float h(vec2 p){vec3 s=fract(p.xyx*vec3(.1031,.103,.0973));s+=dot(s,s.yzx+33.33);return fract((s.x+s.y)*s.z);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
float fb(vec2 p){float a=0.,w=.5;for(int i=0;i<4;i++){a+=w*n(p);p=mat2(1.6,1.2,-1.2,1.6)*p;w*=.5;}return a;}
vec3 pal(float x){return .5+.5*cos(6.283*(x+vec3(0.,.33,.67)));}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}

float belt(float x){
 return smoothstep(1.18,1.24,x)*(1.-smoothstep(2.12,2.15,x))*
 (.18+.82*smoothstep(.009,.022,abs(x-1.76)))*
 (.45+.35*n(vec2(x*145.,2.))+.2*sin(x*83.));
}
vec3 world(vec3 sky,vec2 p,float phase,float side){
 float age=fract(phase), id=floor(phase), kind=mod(id,3.);
 float zoom=.071/(1.04-age);
 vec2 center=side*vec2(.69,-.84)*zoom*(.42+age*1.12);
 vec2 d=rot(side*.43)*(p-center)/zoom;
 float r=length(d);
 if(r>2.2)return sky;
 vec3 L=normalize(vec3(-side*.86,.65,.09+.34*kind));
 vec3 axis=vec3(0.,.96,.28);
 vec3 air=kind<1.?vec3(.37,.66,1.):kind<2.?vec3(.12,.62,1.):vec3(1.,.27,.055);
 float glow=max(0.,dot(d/max(r,.001),L.xy));
 vec3 outc=sky;
 if(r<1.){
  vec3 N=vec3(d,sqrt(1.-r*r));
  float mu=dot(N,L),day=smoothstep(-.11,.21,mu)*sqrt(max(.01,mu+.07));
  vec2 uv=vec2(atan(N.x,N.z)+t*.055,asin(dot(N,axis)));
  float f=fb(uv*4.+id);
  vec3 albedo, emission=vec3(0.);
  if(kind<1.){
   vec2 v=vec2(uv.x-t*.055+.37,uv.y+.17)*vec2(3.,7.);
   float storm=exp(-dot(v,v));
   float lat=uv.y+.068*(f-.48)+.05*storm*sin(atan(v.y,v.x)*2.+storm*6.-t*.2);
   float stripe=.45+.22*sin(lat*23.+f)+.22*sin(lat*44.)+.11*sin(lat*167.);
   albedo=mix(vec3(.11,.15,.28),vec3(1.5,.87,.45),stripe);
   albedo=mix(albedo,vec3(1.55,1.28,.98),smoothstep(.49,.72,fb(vec2(uv.x*3.,lat*57.))));
   albedo*=1.-storm*.53;
   vec3 hit=N-L*dot(N,axis)/dot(L,axis);
   if(dot(N,axis)<0.)day*=1.-belt(length(hit))*.85;
  }else if(kind<2.){
   float land=smoothstep(.46,.51,f);
   albedo=mix(vec3(.018,.14,.36),vec3(.25,.49,.28),land);
   albedo+=pow(max(0.,dot(N,normalize(L+vec3(0,0,1)))),65.)*(1.-land);
   albedo=mix(albedo,vec3(1.4),smoothstep(.52,.71,fb(uv*8.+f*3.+t*.015)));
   emission=vec3(1.,.52,.12)*land*step(.93,n(uv*250.))*(1.-day);
  }else{
   albedo=vec3(.28,.19,.18)*(.3+fb(uv*24.)*2.);
   emission=vec3(2.6,.41,.032)*exp(-abs(f-.47)*86.);
  }
  outc=albedo*(.038+day)+emission+air*(.07+glow)*pow(1.-N.z,3.)*1.8;
 }else outc+=air*(.08+glow)*(exp((1.-r)*24.)*.45+exp((1.-r)*150.));
 if(kind<1.){
  vec3 ring=vec3(d,-d.y*.96/.28);
  float rr=length(ring);
  if(rr<2.16&&(r>=1.||d.y<0.)){
   float shadow=length(ring-L*min(0.,dot(ring,L)));
   vec3 dust=mix(vec3(.52,.59,.78),vec3(1.65,1.25,.84),n(vec2(rr*14.,3.)));
   outc=mix(outc,dust*(.07+.93*smoothstep(.96,1.03,shadow)),belt(rr));
  }
 }
 return mix(sky,outc,smoothstep(0.,.21,age)*(1.-smoothstep(.92,1.,age)));
}
void main(){
 vec2 p=(gl_FragCoord.xy-.5*res)/res.y+tilt*.055+vec2(sin(t*.13),cos(t*.16))*.018;
 float r=length(p),jump=min(1.,warp*.11);
 vec2 q=rot(.62)*p*4.+vec2(t*.024,0.);
 float f=fb(q),g=fb(q*2.3+f*3.);
 float band=exp(-abs(q.y+f*1.4-.63)*1.65);
 vec3 cold=mix(vec3(.075,.29,1.),vec3(.62,.11,.87),.5+.5*sin(t*.09+colorShift*6.));
 vec3 c=vec3(.003,.006,.019)+band*mix(cold,vec3(.12,.79,1.),smoothstep(.43,.68,f))*g*g*2.;
 c+=band*vec3(.55,.42,.75)*exp(-abs(g-.55)*36.)*.22;
 vec2 sun=p-vec2(-.125+.043*sin(t*.14),.16);
 float b=length(sun);
 c+=vec3(1.,.61,.32)*(.003/(b+.0003)+.48*exp(-b*31.)+.4*exp(-abs(sun.y)*850.-abs(sun.x)*15.));
 vec2 gal=rot(-.65)*(p-vec2(.08+.04*sin(t*.08),.29));
 gal.y*=2.7;
 float gr=length(gal);
 float arms=.5+.5*cos(2.*atan(gal.y,gal.x)-5.*log(.012+gr)+g*3.+t*.08);
 c+=exp(-gr*16.)*(cold*arms*arms*(.6+g)+vec3(1.,.76,.49)*exp(-gr*61.)*2.);
 for(int j=0;j<5;j++){
  float k=float(j),ph=t*.078+k*.2,z=1.-fract(ph);
  float sc=j==0?128.:53.*(z+.08);
  vec2 st=(j==0?p*.98:p)*sc;
  vec2 cell=floor(st)+(j==0?0.:floor(ph))+k*73.;
  float v=h(cell);
  if(v>density*(j==0?.38:.26))continue;
  vec2 d=fract(st)-.5-(vec2(h(cell+7.),h(cell+22.))-.5)*.55;
  vec2 dir=p/max(.0001,r);
  float trail=j==0?0.:min(.21,r*(.15+jump*1.8));
  d-=dir*clamp(dot(d,dir),-trail,0.);
  float sz=j==0?.058:.024+v*.055;
  float dist=dot(d,d)/(sz*sz);
  float fade=j==0?.66:smoothstep(.04,.2,z)*(1.-smoothstep(.8,1.,z));
  c+=mix(vec3(.47,.7,1.),vec3(1.,.78,.53),h(cell+9.))*fade*(2.*exp(-dist)+.13*exp(-dist*.12));
 }
 c=world(c,p,t/16.+.58,1.-2.*mod(floor(t/16.+.58),2.));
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
if(jump>.001){
 float ray=n(vec2(atan(p.y,p.x)*135.,1.+t*.03));
 c+=vec3(.22,.53,1.)*jump*(pow(ray,9.)*2.2*smoothstep(.025,.31,r)+.11/(.13+r*8.));
}
c*=1.-.28*smoothstep(.15,.65,r);
frag=vec4(1.-exp(-c*(.25+bright*1.8)),1.);
}