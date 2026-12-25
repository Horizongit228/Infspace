#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
uniform float accent,depth;
float h(vec2 p){vec3 s=fract(p.xyx*vec3(.1031,.103,.0973));s+=dot(s,s.yzx+33.33);return fract((s.x+s.y)*s.z);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
float fb(vec2 p){float a=0.,w=.5;for(int i=0;i<4;i++){a+=w*n(p);p=mat2(1.6,1.2,-1.2,1.6)*p;w*=.5;}return a;}
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}


float dust(vec2 p){
 vec2 id=floor(p),d=fract(p)-.5;
 float v=h(id);
 d-=(vec2(h(id+5.),h(id+31.))-.5)*.76;
 float s=.048+.044*v;
 return exp(-dot(d,d)/(s*s))*v*v;
}

uniform float mode, glow, scale, shape, angle, motion, detail, offsetX, offsetY;
const float TAU=6.2831853;
vec3 flight(vec2 p){
 float r=max(length(p),.00001);
 float az=atan(p.y,p.x)/TAU+.5;
 vec3 c=vec3(0.);
 // Periodic angular lanes with independently seeded depths.
 for(int i=0;i<5;i++){
  float count=54.+float(i)*17.;
  float x=az*count;
  vec2 id=vec2(mod(floor(x),count),float(i)*73.);
  float phase=t*(.39+.22*h(id+2.))+h(id+8.);
  float z=fract(phase);
  id.y+=mod(floor(phase),257.)*311.;
  if(h(id+9.)>density)continue;
  float rad=.041/(1.059-z);
  if(r>rad*1.46||r<rad*max(.0,.72-.66*shape-warp*.04))continue;
  float thick=(.00012+rad*rad*.018)*(.25+scale*1.5);
  float len=(.42+.7*h(id+41.))*rad*(.045+shape*.53+warp*.032);
  float side=(fract(x)-.18-.64*h(id+3.))*TAU*r/count;
  float along=r-rad;
  float u=clamp(1.+along/len,0.,1.);
  vec2 delta=vec2(side,along-clamp(along,-len,0.));
  float d=length(delta)/thick;
  if(d>18.)continue;
  float light=smoothstep(.04,.21,z)*(1.-smoothstep(.955,1.,z))*(.06+1.32*h(id+1.))*smoothstep(.047,.19,rad);
  vec3 tail=mix(vec3(.32,.055,.92),vec3(.025,.84,1.),accent);
  vec3 head=mix(mix(vec3(1.,.04,.17),vec3(1.,.56,.09),accent),tail,smoothstep(.54,.82,h(id+7.)+colorShift-.5));
  vec3 hue=mix(tail,head,smoothstep(.12,.95,u));
  float bloom=exp(-length(vec2(side,along))/(thick*4.));
  c+=head*bloom*glow*light*.94;
  c+=light*u*((hue+vec3(.77))*exp(-d*d/(.2+u))*3.6+glow*hue*(exp(-d*.37)*1.7+.25*exp(-length(vec2(side,along))/(thick*8.))));
 }
 if(depth>.001){
  float z=fract(t*.21);
  vec2 v=p*(84.-72.*z);
  c+=density*depth*vec3(.41,.61,1.)*dust(v+floor(t*.21))*z*(1.-z)*2.;
 }
 return c;
}
vec3 galaxy(vec2 p){
 vec2 disk=rot((angle-.5)*3.14+.59)*p*exp2(1.-scale*2.);
 disk.y*=1.+shape*1.55;
 float r=length(disk);
 float twist=log(.038+r)*(1.1+detail*1.35)-t*.026;
 vec2 q=rot(twist)*disk;
 float coarse=fb(q*9.+23.);
 float fine=fb(disk*32.+coarse*1.63+q*4.);
 vec2 grain=disk*156.+fine*2.+q*12.;
 float silk=.68*n(grain)+.32*n(grain*2.33);
 float arm=.5+.5*cos(2.*atan(q.y,q.x)+coarse*3.+fine*.7);
 float knots=(.24+fine)*( .4+silk)*(.5+coarse);
 float haze=exp(-r*4.9)*(.32+arm*.94)*knots;
 float dark=smoothstep(.27,.64,coarse*.6+fine*.4);
 vec3 neb=mix(vec3(.26,.26,.88),vec3(.82,.34,.61),.5+.45*sin(colorShift*6.28+r*7.+coarse*3.));
 neb=mix(neb,vec3(.05,.72,.93),max(0.,accent-.55)*2.);
 neb=mix(neb,vec3(1.,.37,.12),max(0.,.55-accent)*1.75);
 vec3 c=vec3(.006,.007,.026)+neb*haze*(.29+1.54*dark);
 c+=vec3(.45,.54,1.)*pow(max(0.,silk),4.)*haze*3.;
 c+=vec3(1.,.52,.38)*exp(-r*18.)*(.25+glow*2.6)*(.42+fine);
 c+=vec3(1.,.85,.59)*exp(-r*74.)*glow*7.;
 c+=vec3(.19,.27,.68)*smoothstep(.34,.79,fb(p*6.+coarse*.45+9.))*smoothstep(-.24,.5,p.y)*.52;
 float lane=abs(fine-.45+.15*(coarse-.5));
 c*=1.-depth*.81*exp(-lane*15.)*smoothstep(.018,.105,r);
 c+=vec3(.94,.72,1.)*haze*smoothstep(.65,.86,silk)*1.2;
 vec2 stars=rot(t*.009)*p;
 vec2 st=stars*23.;
 vec2 id=floor(st);
 if(h(id)>.92){
 vec2 d=fract(st)-.5;
 d-=(vec2(h(id+14.),h(id+71.))-.5)*.64;
 float l=length(d);
 float spikes=exp(-min(abs(d.x),abs(d.y))*145.-l*19.);
 float pulse=.8+.2*sin(t*1.8+h(id)*120.);
 c+=step(.92,h(id))*pulse*density*vec3(.72,.84,1.)*(exp(-l*88.)*4.+glow*(spikes+.37*exp(-l*18.)));
 }
 c+=density*(dust(stars*152.)*.75+dust(stars*390.)*.6+3.*dust(disk*112.)*haze)*vec3(.94,.88,1.);
 return c;
}
void main(){
 vec2 p=(gl_FragCoord.xy-.5*res)/res.y-vec2(offsetX-.5,offsetY-.5)*vec2(.34,.72);
 p+=tilt*.069+motion*.047*vec2(sin(t*.15),sin(t*.11));
 vec3 c;
 if(mode<.5)c=flight(rot(t*(angle-.5)*.24)*p*exp2(.5-detail));
 else c=galaxy(p/(1.+warp*.038));
 frag=vec4(1.-exp(-c*bright*2.15),1.);
}