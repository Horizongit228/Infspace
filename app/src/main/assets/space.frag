#version 300 es
precision highp float;
uniform vec2 res,tilt;
uniform float t,warp,bright,density,colorShift;
out vec4 frag;
uniform float accent,depth,aurora,parallax,progress;
vec2 eye=vec2(0.);
vec3 halo(vec2 p,float power){
 float r=length(p);
 float streak=exp(-abs(p.y)*760.-abs(p.x)*12.);
 return power*(vec3(.17,.38,1.)*(.015/(.027+r)*exp(-r*5.)+.38*streak)+vec3(1.,.73,.56)*exp(-r*145.)*2.);
}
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
 if(aurora>.001){
    float a=atan(p.y,p.x);
    float band=n(vec2(4.*cos(a),4.*sin(a)+t*.055));
    c+=aurora*(halo(p,.6+.13*sin(t*2.))+vec3(.09,.14,.52)*band*exp(-r*7.));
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
 c+=halo(p,aurora*(.77+.23*sin(t*.71)));
 vec2 stars=rot(t*.009)*(p+eye*.12);
 if(aurora>.001){
   vec2 v=rot(-.42)*(p-eye*.064);
   float fil=fb(v*8.+vec2(t*.018,1.));
   float arc=abs(v.y-.19*sin(v.x*6.+.34*sin(t*.17))+.31+.14*(fil-.5));
   c+=aurora*vec3(.11,.39,.95)*exp(-arc*24.)*fil*fil;
 }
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
 c+=density*(dust(stars*152.)*.75+dust((p-eye*.04)*390.)*.6+3.*dust(disk*112.)*haze)*vec3(.94,.88,1.);
 return c;
}
// Radial streaks with periodic lane IDs; no seam across the negative x axis.
vec3 tunnel(vec2 p,float energy){
 float r=max(.0001,length(p));
 float a=atan(p.y,p.x)/TAU+.5;
 vec3 rays=vec3(0.);
 for(int j=0;j<3;j++){
   float k=float(j);
   float count=96.+k*79.;
   float x=(a+.028*progress+.012*sin(6.*r-4.*progress))*count;
   vec2 id=vec2(mod(floor(x),count),k+41.);
   float f=h(id);
   float line=abs(fract(x)-.5);
   float aa=clamp(count/(TAU*r*res.y),.0,.5);
   float sweep=fract(log(.025+r)*.65-progress*(3.+f)+h(id+9.));
   float gate=smoothstep(.02,.27,sweep)*(1.-smoothstep(.3,.98,sweep));
   vec3 tint=mix(vec3(.04,.48,1.),vec3(.76,.21,1.),f);
   rays+=tint*gate*(.08+f*f)*(exp(-line/(.036+.4*aa))*.108/(.036+.4*aa)+.26*exp(-line*5.));
 }
 float front=abs(r-.61*smoothstep(.16,.82,progress));
 return energy*(rays*smoothstep(.025,.25,r)*(.35+density)+halo(p,1.5)
   +vec3(.19,.53,1.)*exp(-front*72.)*.46);
}
void main(){
 vec2 p=(gl_FragCoord.xy-.5*res)/res.y-vec2(offsetX-.5,offsetY-.5)*vec2(.34,.72);
 eye=parallax*(tilt+motion*.45*vec2(sin(t*.15),sin(t*.11)));
 p+=eye*.097;
 float energy=warp/12.;
 if(energy>.001)p=rot(energy*.24)*p*(1.+.21*energy);
 vec3 c;
 if(mode<.5)c=flight(rot(t*(angle-.5)*.24)*p*exp2(.5-detail));
 else c=galaxy(p/(1.+warp*.038));
 if(energy>.001)c=c*(1.-.46*energy)+tunnel(p,energy);
 frag=vec4(1.-exp(-c*bright*2.15),1.);
}