"""Keyframes for the Red Maw and Nhaal: writes client/boss/RedMawModel.java and NhaalModel.java (edit here, not there).
A channel is (kind, part, [(seconds, x, y, z), ...]); kind is rot, snap (straight steps, for the blow) or pos (pixels, up +)."""
import os
D=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/java/com/dusklegion/client/boss/')
def ch(kind, part, keys):
    # keys: list of (t, x, y, z)
    flat=', '.join('%sF, %s, %s, %s'%(fmt(t),num(x),num(y),num(z)) for t,x,y,z in keys)
    return '            .addAnimation("%s", Anim.%s(%s))'%(part,kind,flat)
def num(v):
    # a float literal where it is not a whole number (the varargs are float)
    s=fmt(v)
    return s if '.' not in s else s+'F'
def fmt(v):
    s=('%.3f'%v).rstrip('0').rstrip('.')
    return '0' if s in ('-0','') else s
def anim(name, length, chans, loop=False, comment=''):
    out=[]
    if comment: out.append('    // '+comment)
    out.append('    static final AnimationDefinition %s = Anim.of(%sF)%s'%(name,fmt(length),'.looping()' if loop else ''))
    for c in chans: out.append(ch(*c))
    out.append('            .build();')
    return '\n'.join(out)
Z=(0,0,0)
def k(*a): return a

# ------------------------------------------------------------------ the Red Maw
def seg_pounce(base, air0, air1, land):
    # crouch until air0, airborne air0..air1, land at land, settle 0.3 later
    return {
      'body_root':[(base,0,0,0),(air0-0.05,0,-3,1),(air0+0.05,0,1,-1),(air1-0.05,0,1,-1),(land,0,-2,0),(land+0.3,0,0,0)],
      'chest':[(base,0,0,0),(air0-0.05,8,0,0),(air0+0.05,-15,0,0),(air1-0.05,5,0,0),(land,10,0,0),(land+0.3,0,0,0)],
      'leg_fr':[(base,0,0,0),(air0-0.05,20,0,0),(air0+0.05,-65,0,0),(air1-0.05,-50,0,0),(land,10,0,0),(land+0.3,0,0,0)],
      'leg_fl':[(base,0,0,0),(air0-0.05,20,0,0),(air0+0.05,-65,0,0),(air1-0.05,-50,0,0),(land,10,0,0),(land+0.3,0,0,0)],
      'leg_rr':[(base,0,0,0),(air0-0.05,-25,0,0),(air0+0.05,55,0,0),(air1-0.05,40,0,0),(land,-10,0,0),(land+0.3,0,0,0)],
      'leg_rl':[(base,0,0,0),(air0-0.05,-25,0,0),(air0+0.05,55,0,0),(air1-0.05,40,0,0),(land,-10,0,0),(land+0.3,0,0,0)],
      'jaw':[(base,0,0,0),(air0+0.05,35,0,0),(land-0.05,40,0,0),(land+0.05,0,0,0)],
      'tail':[(base,0,0,0),(air0+0.05,30,0,0),(land,10,0,0),(land+0.3,0,0,0)],
    }
def merge(*segs, end=None):
    out={}
    for s in segs:
        for p,ks in s.items():
            out.setdefault(p,[]).extend(ks)
    res=[]
    for p,ks in out.items():
        ks=sorted(ks)
        # drop duplicate times (keep the last)
        dd=[]
        for kk in ks:
            if dd and abs(dd[-1][0]-kk[0])<1e-6: dd[-1]=kk
            else: dd.append(kk)
        if end is not None and dd[-1][0] < end: dd.append((end,0,0,0))
        res.append(('pos' if p=='body_root' else 'rot', p, dd))
    return res

maw=[]
maw.append(anim('IDLE',2.4,[('pos','chest',[(0,0,0,0),(1.2,0,0.4,0),(2.4,0,0,0)]),
    ('rot','tail',[(0,0,-8,0),(1.2,0,8,0),(2.4,0,-8,0)]),('rot','jaw',[(0,0,0,0),(1.2,6,0,0),(2.4,0,0,0)]),
    ('rot','neck',[(0,0,0,0),(1.2,3,0,0),(2.4,0,0,0)])],loop=True))
maw.append(anim('WALK',0.7,[('rot','leg_fr',[(0,30,0,0),(0.35,-30,0,0),(0.7,30,0,0)]),('rot','leg_rl',[(0,30,0,0),(0.35,-30,0,0),(0.7,30,0,0)]),
    ('rot','leg_fl',[(0,-30,0,0),(0.35,30,0,0),(0.7,-30,0,0)]),('rot','leg_rr',[(0,-30,0,0),(0.35,30,0,0),(0.7,-30,0,0)]),
    ('pos','chest',[(0,0,0,0),(0.175,0,0.6,0),(0.35,0,0,0),(0.525,0,0.6,0),(0.7,0,0,0)]),
    ('rot','tail',[(0,10,-12,0),(0.35,10,12,0),(0.7,10,-12,0)]),('rot','neck',[(0,0,0,0),(0.35,4,0,0),(0.7,0,0,0)])],loop=True))
maw.append(anim('BITE',1.55,[('snap','neck',[(0,0,0,0),(0.55,-25,0,0),(0.7,-28,0,0),(0.78,22,0,0),(1.0,18,0,0),(1.55,0,0,0)]),
    ('rot','head',[(0,0,0,0),(0.55,-15,0,0),(0.78,10,0,0),(1.55,0,0,0)]),
    ('snap','jaw',[(0,0,0,0),(0.55,45,0,0),(0.7,50,0,0),(0.78,0,0,0),(1.55,0,0,0)]),
    ('pos','chest',[(0,0,0,0),(0.55,0,0,2),(0.78,0,0,-3),(1.55,0,0,0)]),
    ('rot','leg_fr',[(0,0,0,0),(0.78,-20,0,0),(1.55,0,0,0)]),('rot','leg_fl',[(0,0,0,0),(0.78,-20,0,0),(1.55,0,0,0)])],
    comment='rears its head, then snaps (0.7 s)'))
maw.append(anim('POUNCE',2.4,merge(seg_pounce(0,0.9,1.5,1.5),end=2.4),comment='a crouch, then across the room onto the circle (lands at 1.5 s)'))
maw.append(anim('TAIL',1.9,[('snap','body_root',[(0,0,0,0),(0.75,0,-35,0),(0.8,0,-35,0),(1.1,0,325,0),(1.9,0,360,0)]),
    ('rot','tail',[(0,0,0,0),(0.75,20,-30,0),(1.1,25,40,0),(1.9,0,0,0)]),('pos','chest',[(0,0,0,0),(0.75,0,-1,0),(1.9,0,0,0)])],
    comment='winds round, then spins once, the tail whipping out (0.8 s to 1.1 s)'))
gal=[]
t=1.1
legs={'leg_fr':(-45,40),'leg_fl':(-40,45),'leg_rr':(40,-40),'leg_rl':(45,-45)}
chans={p:[(0,0,0,0)] for p in legs}
chans['leg_fr']+= [(0.3,0,0,0),(0.5,-30,0,0),(0.7,20,0,0),(0.9,-30,0,0)]
for p in legs: chans[p].append((1.1,0,0,0))
i=0; tt=1.25
while tt<2.0:
    for p,(a,b) in legs.items(): chans[p].append((tt, a if i%2==0 else b,0,0))
    i+=1; tt+=0.15
for p in legs: chans[p]+= [(2.05,0,0,0),(3.1,0,0,0)]
cl=[('rot',p,ks) for p,ks in chans.items()]
cl+= [('rot','neck',[(0,0,0,0),(0.3,30,0,0),(2.0,30,0,0),(3.1,0,0,0)]),('rot','head',[(0,0,0,0),(0.3,10,0,0),(2.0,10,0,0),(3.1,0,0,0)]),
      ('pos','body_root',[(0,0,0,0),(0.3,0,-1.5,0),(2.0,0,-1.5,0),(3.1,0,0,0)]),('rot','tail',[(0,0,0,0),(1.1,25,0,0),(2.0,25,0,0),(3.1,0,0,0)])]
maw.append(anim('CHARGE',3.1,cl,comment='head down, a paw scraping, then a gallop down the line (1.1 s to 2.0 s)'))
rear=lambda t0,t1,t2,t3,jaw=50:[('rot','chest',[(0,0,0,0),(t0,-28,0,0),(t1,-28,0,0),(t2,8,0,0),(t3,0,0,0)]),
    ('rot','haunch',[(0,0,0,0),(t0,28,0,0),(t1,28,0,0),(t2,-8,0,0),(t3,0,0,0)]),
    ('rot','leg_fr',[(0,0,0,0),(t0,-40,0,0),((t0+t1)/2,-20,0,0),(t1,-40,0,0),(t2,5,0,0),(t3,0,0,0)]),
    ('rot','leg_fl',[(0,0,0,0),(t0,-20,0,0),((t0+t1)/2,-40,0,0),(t1,-20,0,0),(t2,5,0,0),(t3,0,0,0)]),
    ('rot','neck',[(0,0,0,0),(t0,-35,0,0),(t1,-35,0,0),(t2,10,0,0),(t3,0,0,0)]),('rot','head',[(0,0,0,0),(t0,-10,0,0),(t1,-10,0,0),(t3,0,0,0)]),
    ('rot','jaw',[(0,0,0,0),(t0,jaw,0,0),(t1,jaw,0,0),(t2,0,0,0),(t3,0,0,0)]),('rot','tail',[(0,0,0,0),(t0,35,0,0),(t1,35,0,0),(t3,0,0,0)]),
    ('pos','body_root',[(0,0,0,0),(t2,0,-2,0),(t3,0,0,0)])]
maw.append(anim('HOWL',3.7,rear(0.9,2.6,2.75,3.7),comment='rears up and howls (the geysers come at 2.2 s)'))
segs=[seg_pounce(1.5*k,1.5*k+0.6,1.5*k+1.2,1.5*k+1.2) for k in range(3)]
maw.append(anim('FRENZY',5.5,merge(*segs,end=5.5),comment='three pounces, a second and a half each'))
maw.append(anim('STAGGER',3.0,[('pos','body_root',[(0,0,0,0),(0.25,0,-5,0),(2.6,0,-5,0),(3.0,0,0,0)]),
    ('rot','leg_fr',[(0,0,0,0),(0.25,-30,0,30),(2.6,-30,0,30),(3.0,0,0,0)]),('rot','leg_fl',[(0,0,0,0),(0.25,-30,0,-30),(2.6,-30,0,-30),(3.0,0,0,0)]),
    ('rot','leg_rr',[(0,0,0,0),(0.25,20,0,20),(2.6,20,0,20),(3.0,0,0,0)]),('rot','leg_rl',[(0,0,0,0),(0.25,20,0,-20),(2.6,20,0,-20),(3.0,0,0,0)]),
    ('rot','neck',[(0,0,0,0),(0.25,35,0,0),(2.6,35,0,0),(3.0,0,0,0)]),('rot','jaw',[(0,0,0,0),(0.4,25,0,0),(1.0,15,0,0),(1.6,25,0,0),(2.6,20,0,0),(3.0,0,0,0)]),
    ('rot','tail',[(0,0,0,0),(0.25,-30,0,0),(2.6,-30,0,0),(3.0,0,0,0)])],comment='its legs go out from under it'))
maw.append(anim('RAGE',3.0,rear(0.5,2.3,2.5,3.0,55),comment='rears and howls, then crashes down (2.5 s)'))

maw_src='''package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.RedMaw;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** Varkath, the Red Maw: a crimson hound the size of a cart, a back of bone, four burning eyes. Keyframes from tools/boss_anims.py. */
public class RedMawModel extends HierarchicalModel<RedMaw> {
%s

    private final ModelPart root;
    private final ModelPart neck;

    public RedMawModel(ModelPart root) {
        this.root = root;
        this.neck = root.getChild("body_root").getChild("chest").getChild("neck");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(RedMaw e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.8F, 2.0F);
            this.neck.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.5F;
            this.neck.xRot += headPitch * ((float) Math.PI / 180.0F) * 0.4F;
        }
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[RedMaw.BITE], BITE, age);
        this.animate(e.anims[RedMaw.POUNCE], POUNCE, age);
        this.animate(e.anims[RedMaw.TAIL], TAIL, age);
        this.animate(e.anims[RedMaw.CHARGE], CHARGE, age);
        this.animate(e.anims[RedMaw.HOWL], HOWL, age);
        this.animate(e.anims[RedMaw.FRENZY], FRENZY, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
''' % '\n'.join(maw)
open(D+'RedMawModel.java','w').write(maw_src)

# ------------------------------------------------------------------ Nhaal
nh=[]
nh.append(anim('IDLE',3.0,[('rot','torso',[(0,0,0,0),(1.5,2,0,0),(3.0,0,0,0)]),('rot','cloak',[(0,0,0,0),(1.5,6,0,2),(3.0,0,0,0)]),
    ('rot','arm_r',[(0,0,0,0),(1.5,-3,0,0),(3.0,0,0,0)]),('rot','head',[(0,0,0,0),(1.5,0,4,0),(3.0,0,0,0)])],loop=True))
nh.append(anim('WALK',1.4,[('rot','leg_r',[(0,25,0,0),(0.7,-25,0,0),(1.4,25,0,0)]),('rot','leg_l',[(0,-25,0,0),(0.7,25,0,0),(1.4,-25,0,0)]),
    ('rot','arm_l',[(0,-12,0,0),(0.7,12,0,0),(1.4,-12,0,0)]),('rot','cloak',[(0,8,0,0),(0.7,14,0,0),(1.4,8,0,0)]),
    ('rot','tasset_f',[(0,-8,0,0),(0.7,6,0,0),(1.4,-8,0,0)]),
    ('pos','hips',[(0,0,0,0),(0.35,0,0.6,0),(0.7,0,0,0),(1.05,0,0.6,0),(1.4,0,0,0)])],loop=True))
nh.append(anim('SWEEP',1.9,[('rot','torso',[(0,0,0,0),(0.85,0,40,0),(0.9,0,35,0),(1.0,0,-50,0),(1.9,0,0,0)]),
    ('snap','arm_r',[(0,0,0,0),(0.85,-100,0,60),(0.9,-95,0,55),(1.0,-80,0,-75),(1.4,-60,0,-55),(1.9,0,0,0)]),
    ('rot','blade',[(0,0,0,0),(0.85,-30,0,0),(1.0,10,0,0),(1.9,0,0,0)]),('rot','leg_l',[(0,0,0,0),(0.9,-25,0,0),(1.9,0,0,0)]),
    ('pos','hips',[(0,0,0,0),(1.0,0,-1,-2),(1.9,0,0,0)]),('rot','cloak',[(0,0,0,0),(1.0,25,0,10),(1.9,0,0,0)])],
    comment='a wide sweep from the right (0.9 s)'))
nh.append(anim('IMPALE',2.7,[('snap','arm_r',[(0,0,0,0),(0.9,-175,0,10),(0.95,-170,0,5),(1.05,-40,0,5),(2.0,-40,0,5),(2.7,0,0,0)]),
    ('snap','arm_l',[(0,0,0,0),(0.9,-175,0,-10),(0.95,-170,0,-5),(1.05,-45,0,-10),(2.0,-45,0,-10),(2.7,0,0,0)]),
    ('rot','blade',[(0,0,0,0),(0.9,-20,0,0),(1.05,55,0,0),(2.0,55,0,0),(2.7,0,0,0)]),
    ('snap','torso',[(0,0,0,0),(0.9,-15,0,0),(1.05,40,0,0),(2.0,38,0,0),(2.7,0,0,0)]),
    ('pos','hips',[(0,0,0,0),(0.9,0,0,1),(1.05,0,-4,-1),(2.0,0,-4,-1),(2.7,0,0,0)]),
    ('rot','leg_r',[(0,0,0,0),(1.05,-35,0,0),(2.0,-35,0,0),(2.7,0,0,0)]),('rot','leg_l',[(0,0,0,0),(1.05,25,0,0),(2.0,25,0,0),(2.7,0,0,0)])],
    comment='the blade driven into the floor (1.0 s): the spikes run out from it'))
nh.append(anim('GRASP',2.4,[('rot','arm_l',[(0,0,0,0),(0.4,-60,0,-20),(1.2,-95,0,-10),(1.3,-100,0,-5),(1.4,-40,0,-20),(2.4,0,0,0)]),
    ('rot','torso',[(0,0,0,0),(1.2,10,-15,0),(1.4,-5,20,0),(2.4,0,0,0)]),('rot','head',[(0,0,0,0),(1.2,10,0,0),(2.4,0,0,0)]),
    ('rot','arm_r',[(0,0,0,0),(1.2,20,0,15),(2.4,0,0,0)])],comment='a hand reaches out over the circle, and closes (1.3 s)'))
nh.append(anim('BLINK',1.9,[('pos','hips',[(0,0,0,0),(0.45,0,-3,0),(0.5,0,-3,0),(0.6,0,0,0),(1.9,0,0,0)]),
    ('rot','cloak',[(0,0,0,0),(0.45,50,0,0),(0.6,10,0,0),(1.9,0,0,0)]),
    ('snap','arm_r',[(0,0,0,0),(0.6,-110,0,60),(1.05,-115,0,65),(1.15,-70,0,-70),(1.5,-55,0,-50),(1.9,0,0,0)]),
    ('snap','torso',[(0,0,0,0),(0.6,0,35,0),(1.05,0,40,0),(1.15,0,-45,0),(1.9,0,0,0)])],
    comment='gone into his cloak (0.5 s), out behind you, a cut (1.1 s)'))
nh.append(anim('LEGION',2.8,[('rot','arm_l',[(0,0,0,0),(0.5,-170,0,-15),(1.4,-175,0,-15),(1.55,-20,0,-30),(2.8,0,0,0)]),
    ('rot','head',[(0,0,0,0),(0.5,-25,0,0),(1.4,-25,0,0),(1.55,15,0,0),(2.8,0,0,0)]),
    ('rot','torso',[(0,0,0,0),(1.4,-10,0,0),(1.55,20,0,0),(2.8,0,0,0)]),('pos','hips',[(0,0,0,0),(1.55,0,-2,0),(2.8,0,0,0)])],
    comment='a hand to the dark above, brought down (1.5 s): his knights rise'))
nh.append(anim('STARFALL',3.8,[('rot','arm_r',[(0,0,0,0),(0.8,-180,0,5),(3.0,-180,0,5),(3.8,0,0,0)]),('rot','blade',[(0,0,0,0),(0.8,-35,0,0),(3.0,-35,0,0),(3.8,0,0,0)]),
    ('rot','arm_l',[(0,0,0,0),(0.8,-150,0,-30),(3.0,-150,0,-30),(3.8,0,0,0)]),('rot','head',[(0,0,0,0),(0.8,-30,0,0),(3.0,-30,0,0),(3.8,0,0,0)]),
    ('rot','torso',[(0,0,0,0),(0.8,-10,0,0),(3.0,-10,0,0),(3.8,0,0,0)]),('rot','cloak',[(0,0,0,0),(0.8,20,0,0),(3.0,20,0,0),(3.8,0,0,0)])],
    comment='the blade held up to the dark while the stars come down'))
nh.append(anim('ECLIPSE',3.8,[('rot','arm_r',[(0,0,0,0),(1.0,-90,0,80),(2.4,-100,0,85),(2.5,-30,0,20),(3.2,-30,0,20),(3.8,0,0,0)]),
    ('rot','arm_l',[(0,0,0,0),(1.0,-90,0,-80),(2.4,-100,0,-85),(2.5,-30,0,-20),(3.2,-30,0,-20),(3.8,0,0,0)]),
    ('rot','head',[(0,0,0,0),(1.0,-35,0,0),(2.4,-35,0,0),(2.5,10,0,0),(3.8,0,0,0)]),
    ('pos','hips',[(0,0,0,0),(1.0,0,2,0),(2.4,0,3,0),(2.5,0,-3,0),(3.2,0,-3,0),(3.8,0,0,0)]),
    ('rot','cloak',[(0,0,0,0),(1.0,35,0,0),(2.4,45,0,0),(2.5,5,0,0),(3.8,0,0,0)])],
    comment='arms wide, rising, as the light goes (the dark falls at 2.5 s)'))
nh.append(anim('NOVA',3.8,[('snap','arm_r',[(0,0,0,0),(0.9,-170,0,20),(1.0,-60,0,25),(3.0,-60,0,25),(3.8,0,0,0)]),
    ('snap','arm_l',[(0,0,0,0),(0.9,-170,0,-25),(1.0,-60,0,-20),(3.0,-60,0,-20),(3.8,0,0,0)]),
    ('rot','blade',[(0,0,0,0),(0.9,-10,0,0),(1.0,60,0,0),(3.0,60,0,0),(3.8,0,0,0)]),
    ('rot','torso',[(0,0,0,0),(0.9,-10,0,0),(1.0,40,0,0),(3.0,40,0,0),(3.8,0,0,0)]),
    ('pos','hips',[(0,0,0,0),(1.0,0,-4,0),(3.0,0,-4,0),(3.8,0,0,0)]),
    ('rot','leg_r',[(0,0,0,0),(1.0,-60,0,0),(3.0,-60,0,0),(3.8,0,0,0)]),('rot','leg_l',[(0,0,0,0),(1.0,10,0,0),(3.0,10,0,0),(3.8,0,0,0)])],
    comment='the blade driven down (1.0 s): rings of night go out from it'))
nh.append(anim('STAGGER',3.0,[('pos','hips',[(0,0,0,0),(0.3,0,-6,0),(2.5,0,-6,0),(3.0,0,0,0)]),
    ('rot','leg_r',[(0,0,0,0),(0.3,-70,0,0),(2.5,-70,0,0),(3.0,0,0,0)]),('rot','leg_l',[(0,0,0,0),(0.3,60,0,0),(2.5,60,0,0),(3.0,0,0,0)]),
    ('rot','torso',[(0,0,0,0),(0.3,25,0,0),(2.5,25,0,0),(3.0,0,0,0)]),('rot','arm_r',[(0,0,0,0),(0.3,-20,0,25),(2.5,-20,0,25),(3.0,0,0,0)]),
    ('rot','head',[(0,0,0,0),(0.3,30,0,0),(2.5,30,0,0),(3.0,0,0,0)])],comment='down on one knee, leaning on the blade'))
nh.append(anim('RAGE',3.0,[('rot','arm_r',[(0,0,0,0),(0.6,-30,0,75),(2.4,-30,0,75),(2.5,-60,0,0),(3.0,0,0,0)]),
    ('rot','arm_l',[(0,0,0,0),(0.6,-30,0,-75),(2.4,-30,0,-75),(2.5,-60,0,0),(3.0,0,0,0)]),
    ('rot','head',[(0,0,0,0),(0.6,-30,0,0),(2.4,-30,0,0),(3.0,0,0,0)]),('pos','hips',[(0,0,0,0),(2.4,0,0,0),(2.5,0,-3,0),(3.0,0,0,0)]),
    ('rot','cloak',[(0,0,0,0),(0.6,40,0,0),(2.4,40,0,0),(3.0,0,0,0)])],comment='arms out, the dark pouring off him'))
nh_src='''package com.dusklegion.client.boss;

import com.dusklegion.boss.GateBoss;
import com.dusklegion.boss.Nhaal;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;

/** Nhaal, Who Waits Below: a crowned, faceless sovereign in black plate with a blade as long as a man. Keyframes from tools/boss_anims.py. */
public class NhaalModel extends HierarchicalModel<Nhaal> {
%s

    private final ModelPart root;
    private final ModelPart head;

    public NhaalModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("body_root").getChild("hips").getChild("torso").getChild("head");
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(Nhaal e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        int m = e.move();
        if (m == 0) {
            this.animateWalk(WALK, limbSwing, limbSwingAmount, 1.5F, 2.0F);
            this.head.yRot += headYaw * ((float) Math.PI / 180.0F) * 0.6F;
            this.head.xRot += headPitch * ((float) Math.PI / 180.0F) * 0.5F;
        }
        this.animate(e.idle, IDLE, age);
        this.animate(e.anims[Nhaal.SWEEP], SWEEP, age);
        this.animate(e.anims[Nhaal.IMPALE], IMPALE, age);
        this.animate(e.anims[Nhaal.GRASP], GRASP, age);
        this.animate(e.anims[Nhaal.BLINK], BLINK, age);
        this.animate(e.anims[Nhaal.LEGION], LEGION, age);
        this.animate(e.anims[Nhaal.STARFALL], STARFALL, age);
        this.animate(e.anims[Nhaal.ECLIPSE], ECLIPSE, age);
        this.animate(e.anims[Nhaal.NOVA], NOVA, age);
        this.animate(e.anims[GateBoss.STAGGER], STAGGER, age);
        this.animate(e.anims[GateBoss.RAGE], RAGE, age);
        this.animate(e.anims[GateBoss.SPAWN], RAGE, age);
    }
}
''' % '\n'.join(nh)
open(D+'NhaalModel.java','w').write(nh_src)
print('ok')
