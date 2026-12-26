# Adds the 0.8 layer (inner wall, garage doors, shared roof, cells, sirens, vehicles, staff) to base.txt
import re
P='src/main/resources/data/scpfacility/base.txt'
lines=[l for l in open(P).read().split('\n') if l]
assert not any(l.startswith(('G ','N ')) for l in lines), 'already expanded'
def X(px): return round((px-870)/5)
def Z(py): return round((py-885)/5)
solid=set(); taken=set(); floors=[]; signs={}
for l in lines:
    p=l.split(' ')
    if p[0]=='F':
        x1,y1,z1,x2,y2,z2=map(int,p[2:8])
        if p[1]=='floor' and y1==0: floors.append((x1,z1,x2,z2))
        if y2>=1 and p[1]!='air':
            solid.update((x,z) for x in range(x1,x2+1) for z in range(z1,z2+1))
    elif p[0]=='T': signs[(int(p[1]),int(p[3]))]=' '.join(p[4:]).split('|')[0]
    elif p[0]=='B' and int(p[4])<=3: taken.add((int(p[3]),int(p[5])))
for (x1,z1,x2,z2) in floors: taken.update((x,z) for x in range(x1,x2+1) for z in range(z1,z2+1))
taken|=solid
new=[l for l in lines if not l.startswith('F bars') and not (l.startswith('D ') and l.endswith('Ангары'))]
def F(b,x1,y1,z1,x2,y2,z2): new.append(f'F {b} {x1} {y1} {z1} {x2} {y2} {z2}')
def B(n,f,x,y,z): new.append(f'B {n} {f} {x} {y} {z}')
def free(x,z,rx=0,rz=0): return all((x+i,z+j) not in taken for i in range(-rx,rx+1) for j in range(-rz,rz+1))
def near(x,z,rx=0,rz=0):
    for r in range(0,30):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if max(abs(i),abs(j))==r and free(x+i,z+j,rx,rz): return x+i,z+j
def claim(x,z,rx=0,rz=0): taken.update((x+i,z+j) for i in range(-rx,rx+1) for j in range(-rz,rz+1))
new.append(f'G south 2 59 1 {Z(225)} Ангары')
# ---- containment cells and rooms
cells=[]
for (x1,z1,x2,z2) in floors:
    name=next((n for (sx,sz),n in signs.items() if x1-1<=sx<=x2+1 and sz==z2+1),None)
    mx=(x1+x2)//2
    if name and name.startswith('Камера'):
        B('bunk_bed','south',x1+1,1,z1+1); B('cell_toilet','south',x2-1,1,z1+1)
        new.append(f'B waypoint_cell north {mx} 1 {(z1+z2)//2}'); cells.append((mx,(z1+z2)//2))
    if x2-x1>=5 and z2-z1>=5:
        new.append(f'S {mx-1} 4 {z1+1} south'); B('loudspeaker','south',mx+2,4,z1+1)
    if name and name.startswith('B Лаборатории'):
        for i,n in enumerate(('lab_bench','centrifuge','chem_tank','lab_bench')): B(n,'south',x1+2+i*2,1,z1+1)
    if name and name.startswith('P Центр'):
        for x in range(x1+2,x2-1,2): B('monitor_wall','south',x,2,z1+1); B('control_desk','south',x,1,z1+4)
    if name and name.startswith('Казармы'):
        for x in range(x1+2,x2-2,3): B('bunk_bed','south',x,1,z1+1); B('ammo_crate','west',x2-1,1,z1+2+(x-x1)//2)
    if name and name.startswith(('Материалы','A Склад','Тех')):
        for x in range(x1+2,x2-1,3): B('shelf','south',x,1,z1+1); B('pallet_boxes','south',x,1,z1+3)
    if name and name.startswith('Генераторы'):
        for x in range(x1+2,x2-1,3): B('generator','south',x,1,z1+2)
    if name and name.startswith('S Химзона'):
        for x in range(x1+2,x2-1,3): B('chem_tank','south',x,1,z1+1); B('barrel_yellow','south',x,1,z1+3)
# passive residents in two cells
for (x,z),n in zip(cells[-2:],('warm_stone','glass_deer')): new.append(f'N {n} {x} 1 {z-1}')
# ---- inner wall with 10x5 garage doors
wx1,wx2,wz1,wz2=X(400),X(1578),Z(152),Z(828)
gates={'south':(0,wz2),'north':(0,wz1),'west':(wx1,Z(505)),'east':(wx2,Z(505))}
def opening(x,z):
    for f,(gx,gz) in gates.items():
        if f=='south' and z==gz and gx-5<=x<=gx+4: return True
        if f=='north' and z==gz and gx-4<=x<=gx+5: return True
        if f=='east' and x==gx and gz-4<=z<=gz+5: return True
        if f=='west' and x==gx and gz-5<=z<=gz+4: return True
    return False
ring=[(x,z) for x in range(wx1,wx2+1) for z in (wz1,wz2)]+[(x,z) for z in range(wz1+1,wz2) for x in (wx1,wx2)]
for i,(x,z) in enumerate(ring):
    if opening(x,z) or (x,z) in solid: continue
    F('wall_concrete',x,1,z,x,5,z); F('floor_hazard',x,6,z,x,6,z); claim(x,z)
    if (x+z)%24==0: new.append(f'S {x} 7 {z} up')
for f,(gx,gz) in gates.items():
    new.append(f'G {f} 2 {gx} 1 {gz} Ворота периметра ({f})')
    for dx in range(-6,7):
        for dz in range(-6,7):
            if (f in ('south','north') and abs(dz)<=2) or (f in ('east','west') and abs(dx)<=2): claim(gx+dx,gz+dz)
# ---- shared roof over the sectors
rx1,rx2,rz1,rz2=X(402),X(1300),Z(242),Z(826)
F('roof_plate',rx1,13,rz1,rx2,13,rz2)
for x in range(rx1+6,rx2-2,12): F('window_glass',x,13,rz1+2,x+1,13,rz2-2)
for x in range(rx1+2,rx2,12):
    for z in range(rz1+3,rz2,10): B('ceiling_panel','down',x,12,z)
for x in range(rx1,rx2+1,24):
    for z in range(rz1,rz2+1,24):
        spot=near(x,z,1,1)
        if spot and rx1<=spot[0]<=rx2 and rz1<=spot[1]<=rz2:
            px,pz=spot; F('wall_hazard',px,1,pz,px,1,pz); F('wall_panel_dark',px,2,pz,px,12,pz); B('floodlight','south',px,5,pz+1); claim(px,pz,1,1)
# ---- vehicles
def vehicle(n,f,x,z,rx=2,rz=4):
    spot=near(x,z,rx,rz)
    if spot: B(n,f,spot[0],1,spot[1]); claim(*spot,rx,rz)
kinds=['car','jeep','car','jeep','truck','car','bus','jeep','truck','car','apc','car']
i=0
for py in (485,565):
    for px in range(1360,1560,30): vehicle(kinds[i%len(kinds)],'north' if py<500 else 'south',X(px),Z(py)); i+=1
for n,px,py in [('ambulance',1215,530),('fire_truck',600,840),('apc',1045,530),('apc',1085,530),('excavator',440,560),('forklift',470,520),('truck',910,150),('jeep',830,850),('car',790,850),('bus',1180,845),('forklift',1200,245),('truck',420,245)]:
    vehicle(n,'north',X(px),Z(py),2,3)
# ---- waypoints
def point(kind,px,py):
    spot=near(X(px),Z(py))
    if spot: B('waypoint_'+kind,'north',spot[0],1,spot[1]); claim(*spot)
for px in (420,520,640,760,870,980,1100,1200):
    for py in (240,505,697): point('patrol',px,py)
for px in (850,890): point('exit',px,862); point('exit',px,135)
for px,py in [(1161,625),(1130,540),(450,365),(455,430),(640,515),(470,780),(1190,260)]: point('work',px,py)
# ---- staff
def staff(role,n,px,py):
    for k in range(n):
        spot=near(X(px)+k*2,Z(py))
        if spot: new.append(f'N npc_{role} {spot[0]} 1 {spot[1]}'); claim(*spot)
staff('class_d',8,590,398); staff('guard',5,600,410); staff('guard',3,830,850); staff('scientist',7,780,300); staff('mtf',6,1060,520)
staff('medic',2,1200,520); staff('engineer',3,440,500); staff('mechanic',2,1350,610)
open(P,'w').write('\n'.join(new)+'\n')
print(len(new),'lines;',len(cells),'cells')
