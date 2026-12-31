# Writes data/scpfacility/base.txt: one building with rooms and corridors inside a walled site.
# Origin = main gate, the base extends to -z (north), y=0 is the ground.
OUT=[]; PLAN={}
def F(b,x1,y1,z1,x2,y2,z2):
    OUT.append(f'F {b} {x1} {y1} {z1} {x2} {y2} {z2}')
    if y1<=1<=y2 or (y2==0 and b!='grass'):
        for x in range(x1,x2+1):
            for z in range(z1,z2+1): PLAN[(x,z)]=b if y2>0 else 'floor:'+b
def B(n,f,x,y,z):
    OUT.append(f'B {n} {f} {x} {y} {z}')
    if y==1: PLAN[(x,z)]='item'
def add(line): OUT.append(line)

WX1,WX2=-80,80                       # building
NZ,ROOMS,DEPTH,CORR=-162,6,16,5
STEP=DEPTH+CORR+2
SZ=NZ+ROOMS*STEP                     # south wall
H=6                                  # wall height, roof at H+1
XW=[-80,-61,-42,-23,-4]; XE=[4,23,42,61,80]

add('A -122 -214 122 4')
F('grass',-120,0,-212,120,0,2)
# ---- floor, outer shell, roof
F('floor',WX1,0,NZ,WX2,0,SZ)
for x1,z1,x2,z2 in [(WX1,NZ,WX2,NZ),(WX1,SZ,WX2,SZ),(WX1,NZ,WX1,SZ),(WX2,NZ,WX2,SZ)]: F('wall_concrete',x1,1,z1,x2,H,z2)
F('roof',WX1,H+1,NZ,WX2,H+1,SZ)

def window_row(z,x1,x2):
    for x in range(x1+3,x2-3,6): F('window_glass',x,3,z,x+1,3,z)
def lights(x1,z1,x2,z2):
    for x in range(x1+2,x2,6):
        for z in range(z1+2,z2,6): F('lamp',x,H+1,z,x,H+1,z)
def furnish(kind,x1,z1,x2,z2):
    def row(names,z,facing='south',y=1,gap=3):
        for i,x in enumerate(range(x1+1,x2,gap)): B(names[i%len(names)],facing,x,y,z)
    if kind=='lab':
        row(['lab_bench','centrifuge','lab_bench','chem_tank'],z1); row(['lab_bench'],z1+6,gap=4); row(['office_chair'],z1+7,'north',gap=4); row(['shelf'],z1+11,gap=5)
    elif kind=='store':
        for z in (z1,z1+5,z1+10): row(['shelf','shelf','crate'],z); row(['pallet_boxes','barrel_yellow'],z+2,gap=4)
    elif kind=='control':
        row(['monitor_wall'],z1,y=2,gap=2); row(['control_desk'],z1+4,gap=2); row(['office_chair'],z1+5,'north',gap=2); row(['server_rack'],z1+11,gap=2)
        for dx in (-3,0,3): add(f'K {(x1+x2)//2+dx} 1 {z1+2} south')
    elif kind=='barracks':
        for z in (z1,z1+4,z1+8):
            for i,x in enumerate(range(x1+1,x2,2)):
                if i%2==0: B('bunk_bed','north',x,1,z+1)
                else: B('locker','south',x,1,z)
        row(['ammo_crate'],z1+12,gap=3)
    elif kind=='med':
        for z in (z1+1,z1+7):
            for x in range(x1+1,x2,3): B('medical_bed','north',x,1,z+1)
        row(['filing_cabinet','sink'],z1+12,gap=4)
    elif kind=='living':
        for z in (z1,z1+5):
            for i,x in enumerate(range(x1+1,x2,3)):
                if i%3==0 or i%3==1: B('bunk_bed','north',x,1,z+1)
                else: B('sofa','south',x,1,z)
        row(['office_table'],z1+10,gap=4); row(['office_chair'],z1+11,'north',gap=4)
    elif kind=='canteen':
        for z in (z1+2,z1+6,z1+10): row(['office_table'],z,gap=3); row(['office_chair'],z+1,'north',gap=3)
    elif kind=='office':
        for z in (z1+1,z1+6,z1+11): row(['office_table'],z,gap=4); row(['computer'],z,y=2,gap=4); row(['office_chair'],z+1,'north',gap=4)
        row(['filing_cabinet'],z1,gap=2)
    elif kind=='server':
        for z in (z1+1,z1+5,z1+9): row(['server_rack'],z,gap=2)
    elif kind=='armory':
        for z in (z1,z1+6): row(['locker','ammo_crate','shelf'],z,gap=2)
    elif kind=='reactor':
        mx,mz=(x1+x2)//2,(z1+z2)//2
        F('floor_hazard',mx-4,0,mz-4,mx+4,0,mz+4)
        for dx in range(-3,4):
            for dz in range(-3,4):
                if abs(dx)+abs(dz)<=4:
                    F('reactor_casing',mx+dx,1,mz+dz,mx+dx,1,mz+dz); F('reactor_casing',mx+dx,H,mz+dz,mx+dx,H,mz+dz)
        F('reactor_core',mx-1,2,mz-1,mx+1,H-1,mz+1)
        for dx,dz in [(-2,-2),(2,-2),(-2,2),(2,2),(-3,0),(3,0),(0,3),(0,-3)]: F('reactor_casing',mx+dx,2,mz+dz,mx+dx,H-1,mz+dz)
        row(['control_desk'],z1,gap=3); add(f'N npc_engineer {x1+2} 1 {mz}')
        for x,z in [(mx-5,mz),(mx+5,mz),(mx,mz+5),(mx,mz-5)]: J('engineer',x,z)
        J('scientist',x1+1,z1+1); J('scientist',x1+7,z1+1)
    elif kind=='power':
        for z in (z1+2,z1+8): row(['generator'],z,gap=4)
        row(['barrel_red'],z1+13,gap=4)
    elif kind=='chem':
        for z in (z1,z1+6): row(['chem_tank','barrel_yellow','barrel_red'],z,gap=3)
    elif kind=='workshop':
        row(['lab_bench','shelf','crate'],z1,gap=2); row(['crate','barrel_yellow','generator'],z1+6,gap=4); add(f'N npc_mechanic {x1+4} 1 {z1+10}')

def J(role,x,z): add(f'J {role} {x} 1 {z}')
def stations(kind,x1,z1,x2,z2):
    mx=(x1+x2)//2
    def at(role,*cells):
        for x,z in cells: J(role,x,z)
    if kind=='lab': at('scientist',(x1+1,z1+1),(x1+7,z1+1)); seats('scientist',z1+7,range(x1+1,x2,4))
    elif kind=='control': at('scientist',(x1+1,z1+3),(x1+5,z1+3),(x2-4,z1+3)); at('guard',(x1+2,z1+1)); at('engineer',(x1+1,z1+12))
    elif kind=='server': at('engineer',(x1+1,z1+2)); at('scientist',(x1+3,z1+6))
    elif kind=='office': seats('scientist',z1+2,range(x1+1,x2,4)); seats('scientist',z1+7,range(x1+1,x2,8))
    elif kind=='med': at('medic',(x1+2,z1+2),(x1+5,z1+8))
    elif kind=='living':
        for z in (z1+3,z1+8):
            for x in range(x1+2,x2-1,3): J('rec',x,z)
    elif kind=='store': at('engineer',(x1+1,z1+1)); at('guard',(x1+4,z1+6))
    elif kind=='armory': at('mtf',(x1+1,z1+1),(x1+5,z1+7)); at('guard',(x1+3,z1+1))
    elif kind=='barracks': at('mtf',(x1+2,z1+1),(x1+6,z1+5))
    elif kind=='power': at('engineer',(x1+1,z1+3),(x1+5,z1+9))
    elif kind=='chem': at('scientist',(x1+1,z1+1),(x1+4,z1+7))
    elif kind=='canteen':
        brief=x1>=-43 and x1<-23
        for z in (z1+3,z1+7,z1+11): seats('brief' if brief else 'eat',z,range(x1+1,x2,3))
    elif kind=='workshop': at('mechanic',(x1+1,z1+1),(x1+5,z1+1)); at('engineer',(x1+3,z1+5))
def seats(role,z,xs):
    for x in xs: J(role,x,z)
def side(x1,z1,x2,z2,left,right):
    for names,x,f in ((left,x1,'east'),(right,x2,'west')):
        for i,n in enumerate(names):
            if n: B(n,f,x,3 if n in ('wall_clock','first_aid','whiteboard','notice_board','fire_cabinet') else 1,z1+2+i*2)
SIDES={'lab':(['whiteboard','specimen_tank','specimen_tank','fume_hood','fume_hood','trash_bin'],['wall_clock','gas_cylinders','fridge',None,'first_aid','biohazard_barrel']),
 'office':(['notice_board','water_cooler','potted_plant','archive_shelf','archive_shelf','trash_bin'],['wall_clock','potted_plant','bench','whiteboard','water_cooler']),
 'med':(['first_aid','fridge','water_cooler',None,'trash_bin'],['wall_clock','potted_plant','bench','first_aid']),
 'canteen':(['vending_machine','vending_machine','fridge','fridge','water_cooler','trash_bin'],['wall_clock','potted_plant','bench','bench','potted_plant','trash_bin']),
 'living':(['potted_plant','vending_machine','bench','notice_board','water_cooler'],['wall_clock','bench','potted_plant','trash_bin']),
 'barracks':(['whiteboard','water_cooler','bench','bench','first_aid'],['wall_clock','notice_board','fire_cabinet','trash_bin']),
 'armory':(['fire_cabinet','bench','first_aid'],['wall_clock','road_barrier','road_barrier']),
 'store':(['gas_cylinders','gas_cylinders',None,'fire_cabinet'],['archive_shelf','archive_shelf','road_barrier','trash_bin']),
 'power':(['fire_cabinet','gas_cylinders','road_barrier','road_barrier'],['first_aid','gas_cylinders','gas_cylinders']),
 'chem':(['biohazard_barrel','biohazard_barrel','gas_cylinders','fume_hood','fire_cabinet'],['first_aid','specimen_tank','specimen_tank','road_barrier']),
 'reactor':(['fire_cabinet','road_barrier','gas_cylinders'],['first_aid','road_barrier','biohazard_barrel']),
 'server':(['fire_cabinet','trash_bin'],['wall_clock','water_cooler']),
 'workshop':(['gas_cylinders','fire_cabinet','trash_bin'],['wall_clock','archive_shelf','road_barrier'])}
def door(x,z,level,name,wide):
    if wide:
        F('air',x-1,1,z,x+1,3,z); add(f'D south {level} {x} 1 {z} {name}')
    else:
        F('air',x,1,z,x,2,z); add(f'H south {level} {x} 1 {z} {name}')

# rooms per row: (name, level, furniture, material). 'cells' = containment wing
PLAN_ROWS=[
 ['scp'],
 ['cells',('Лаборатория 1',3,'lab','wall_white'),('Лаборатория 2',3,'lab','wall_white'),('Архив',3,'office','wall_panel'),('Секретный блок',5,'lab','wall_red')],
 [('Центр управления',4,'control','wall_panel_dark'),('Серверная',4,'server','wall_panel_dark'),('Администрация',4,'office','wall_panel'),('Офисы',2,'office','wall_panel'),
  ('Реактор',4,'reactor','wall_hazard'),('Генераторы',3,'power','wall_hazard'),('Мастерская',2,'workshop','wall_panel'),('Склад материалов',2,'store','wall_panel')],
 [('Казармы МОГ',4,'barracks','wall_panel_dark'),('Оружейная',4,'armory','wall_panel_dark'),('Охрана',2,'barracks','wall_panel'),('Комната отдыха',1,'living','wall_panel'),
  ('Медблок',2,'med','wall_white'),('Изолятор',2,'med','wall_white'),('Химзона',3,'chem','wall_hazard'),('Лаборатория 3',3,'lab','wall_white')],
 [('Жилой блок 1',1,'living','wall_panel'),('Жилой блок 2',1,'living','wall_panel'),('Столовая',1,'canteen','wall_panel'),('Учебный класс',1,'canteen','wall_panel'),
  ('Склад A',2,'store','wall_panel'),('Склад B',2,'store','wall_panel'),('Тех. площадка',2,'power','wall_panel'),('Укрытие',1,'living','wall_concrete')],
 [('Приёмная',1,'office','wall_panel'),('Пост охраны',2,'armory','wall_panel'),('Документы',2,'office','wall_panel'),('Раздевалка',1,'armory','wall_panel'),
  ('Служебный блок',1,'store','wall_panel'),('Уборка',1,'store','wall_panel'),('Гараж',2,'garage','wall_concrete'),None],
]
SCPS=['scp_173','scp_049','scp_096','scp_106','scp_682','scp_939','scp_999','quartz_crab',
      'lantern_wisp','magnet_knot','ink_slug','spring_hopper','moss_giant','frost_shade','warm_stone','glass_deer']
TITLES=['SCP-173','SCP-049','SCP-096','SCP-106','SCP-682','SCP-939','SCP-999','Кварцевый краб',
        'Огонёк','Магнит. клубок','Черн. слизень','Прыгун','Мшистый великан','Инеевая тень','Тёплый камень','Стекл. олень']
cells=0
for r,row in enumerate(PLAN_ROWS):
    z1=NZ+1+r*STEP; z2=z1+DEPTH-1; wall=z2+1; c1=wall+1; c2=c1+CORR-1
    F('floor_steel',WX1+1,0,c1,WX2-1,0,c2); F('floor_hazard',-3,0,wall,3,0,wall)
    if r: F('wall_panel',WX1+1,1,z1-1,WX2-1,H,z1-1)
    slots=[(XW[i],XW[i+1]) for i in range(4)]+[(XE[i],XE[i+1]) for i in range(4)]
    if r==0:
        row=[]; n=0
        for a,b in slots:
            half=(a+b)//2
            for left,right in ((a,half),(half,b)):
                mid=(left+right)//2
                F('containment_wall',left,1,z1,left,H,wall); F('containment_wall',right,1,z1,right,H,wall)
                F('containment_wall',left+1,1,z1,right-1,H,z1); F('containment_wall',left+1,1,wall,right-1,H,wall)
                F('floor_steel',left+1,0,z1+1,right-1,0,z2)
                door(mid,wall,5,TITLES[n],False); F('cell_glass',left+1,2,wall,mid-1,4,wall); F('cell_glass',mid+1,2,wall,right-1,4,wall)
                F('lamp',mid,H+1,z1+4,mid,H+1,z1+4); F('lamp',mid,H+1,z1+11,mid,H+1,z1+11)
                add(f'J scp {mid} 1 {wall-8}'); add(f'N {SCPS[n]} {mid} 1 {wall-8}')
                add(f'T {mid+1} 1 {c1} {TITLES[n]}|Содержание'); add(f'C {mid} {H} {z1+1} south {TITLES[n]}')
                J('scientist',mid-2,c1+1); n+=1
    if r==1: row=['cells',None,None,None]+row[1:]
    if r==5: slots[6]=(42,80)
    if r==5: row=row[:2]+[('ПУНКТ УПРАВЛЕНИЯ',4,'command','wall_panel_dark'),None]+row[4:]; slots[2]=(-42,-4)
    for i,(a,b) in enumerate(slots):
        spec=row[i] if i<len(row) else None
        if spec is None: continue
        if spec=='cells':
            for n in range(12):
                left=-80+n*19//3 if False else -80+round(n*76/12); right=-80+round((n+1)*76/12)
                cells+=1; mid=(left+right)//2
                F('wall_hazard',left,1,z1,left,H,wall); F('wall_hazard',right,1,z1,right,H,wall); F('wall_hazard',left+1,1,wall,right-1,H,wall)
                F('floor_steel',left+1,0,z1,right-1,0,z2)
                door(mid,wall,3,f'Камера {cells}',False); F('cell_glass',mid+1,2,wall,mid+1,2,wall)
                B('bunk_bed','north',left+1,1,z1+1); B('cell_toilet','south',right-1,1,z1)
                add(f'B waypoint_cell north {mid} 1 {wall-3}'); F('lamp',mid,H+1,z1+6,mid,H+1,z1+6)
                add(f'T {mid-1} 2 {c1} Камера {cells}|Допуск 3')
                add(f'C {mid} {H} {z1+1} south Камера {cells}')
                J('guard',mid,c1+2)
            continue
        name,level,kind,mat=spec; mid=(a+b)//2
        if kind=='command':
            F(mat,a,1,z1,a,H,wall); F(mat,b,1,z1,b,H,wall); F(mat,a,1,wall,b,H,wall)
            F('floor_steel',a+1,0,z1,b-1,0,z2); lights(a+1,z1,b-1,z2)
            door(mid,wall,level,name,True); F('cell_glass',a+3,2,wall,mid-4,3,wall); F('cell_glass',mid+4,2,wall,b-3,3,wall)
            F('air',-4,1,z1+6,-4,3,z1+8); add(f'D east {level} -4 1 {z1+7} Пункт управления (боковой вход)')
            for x in range(a+2,b-1,2): B('monitor_wall','south',x,2,z1); B('monitor_wall','south',x,3,z1)
            for z,y in ((z1+4,1),(z1+8,1)):
                for x in range(a+4,b-3,3):
                    B('control_desk','south',x,y,z); B('office_chair','north',x,y,z+1); J('scientist',x,z+1)
                for x in (mid-6,mid,mid+6): add(f'K {x+1} 1 {z} south')
            for k in range(3): B('server_rack','east',a+1,1,z1+3+k*3); B('server_rack','west',b-1,1,z1+9+k*2)
            for x,n in ((a+2,'water_cooler'),(a+4,'potted_plant'),(mid-7,'whiteboard'),(mid+7,'notice_board'),(b-4,'potted_plant'),(b-2,'fire_cabinet')):
                B(n,'north',x,3 if n in ('whiteboard','notice_board','fire_cabinet') else 1,z2)
            J('guard',mid-3,z2-1); J('guard',mid+3,z2-1); J('engineer',a+2,z1+4)
            add(f'C {a+2} {H} {z2} north Пункт управления'); add(f'T {mid+3} 2 {c1} ПУНКТ|УПРАВЛЕНИЯ|Допуск 4'); add(f'S {a+2} 4 {z1+1} south')
            continue
        for wx in (a,b): F(mat,wx,1,z1,wx,H,wall)
        F(mat,a,1,wall,b,H,wall)
        if r and i<len(slots): window_row(wall,a,mid-1); window_row(wall,mid+2,b)
        if kind=='garage':
            F('floor_steel',a+1,0,z1,b-1,0,z2); lights(a+1,z1,b-1,z2)
            F('air',mid-5,1,wall,mid+4,5,wall); add(f'G south {level} {mid} 1 {wall} Гараж (внутренние)')
            F('air',mid-5,1,SZ,mid+4,5,SZ); add(f'G south {level} {mid} 1 {SZ} Гараж (выезд)')
            F('floor_steel',mid-5,0,c1,mid+4,0,c2)
            for k,n in enumerate(('forklift','jeep','truck')): B(n,'north',a+6+k*12,1,z1+6)
            add(f'N npc_mechanic {a+3} 1 {z1+12}')
        else:
            wide=kind in ('control','reactor','barracks','store','canteen')
            door(mid,wall,level,name,wide); lights(a+1,z1,b-1,z2); furnish(kind,a+1,z1,b-1,z2); stations(kind,a+1,z1,b-1,z2); side(a+1,z1,b-1,z2,*SIDES.get(kind,((),())))
            if level<=2 and kind in ('living','canteen','office'):
                for x in range(a+3,b-2,3): J('shelter',x,z2-1)
            add(f'C {a+2} {H} {z2} north {name}')
        add(f'T {mid+2} 2 {c1} {name}|Допуск {level}')
        add(f'S {a+2} 4 {z1} south')
    # corridor equipment
    for x in range(WX1+8,WX2-6,16):
        if r==5 and x>40: continue
        add(f'S {x} 4 {c1} south'); B('loudspeaker','south',x+3,4,c1); B('extinguisher','south',x+6,1,c1)
    for x in range(WX1+5,WX2-3,10): F('lamp',x,H+1,(c1+c2)//2,x,H+1,(c1+c2)//2)
    for x,f,n in [(WX1+1,'east','запад'),(WX2-1,'west','восток')]: add(f'C {x} {H} {(c1+c2)//2} {f} Коридор {r+1} {n}')
    add(f'B waypoint_patrol north -40 1 {(c1+c2)//2}'); add(f'B waypoint_patrol north 40 1 {(c1+c2)//2}'); add(f'B waypoint_patrol north 0 1 {(c1+c2)//2}')
# corridor dressing: pipes under the ceiling, steel columns, benches
for r in range(ROOMS):
    c1=NZ+1+r*STEP+DEPTH+1; c2=c1+CORR-1
    for x in range(WX1+1,WX2):
        if -4<=x<=4 or (r==5 and x>40): continue
        B('ceiling_pipes','north',x,H,c1+1); B('ceiling_duct','north',x,H,c2)
    for x in (-61,-42,-23,23,42,61):
        if r==5 and x>40: continue
        for y in range(1,H):
            B('support_column','south',x,y,c1); B('support_column','north',x,y,c2)
    for x in (-33,33):
        if r: B('bench','north',x,1,c2); B('trash_bin','north',x+2,1,c2)
    for x in (-5,5): B('exit_sign','south',x,5,c1)
# places for tests with a Class-D, in the laboratories of the cell row
for x in (14,33,71): J('test',x,NZ+1+STEP+10)
# central corridor: open all the way from the entrance to the north
F('floor_steel',-3,0,NZ+1,3,0,SZ-1)
for r in range(ROOMS):
    z1=NZ+1+r*STEP; wall=z1+DEPTH
    F('air',-3,1,wall,3,H,wall); F('floor_steel',-3,0,wall,3,0,wall)
    if r: F('air',-3,1,z1-1,3,H,z1-1)
    add(f'C 0 {H} {z1+8} south Главный коридор {r+1}')
    for z in range(z1+2,z1+DEPTH,7): F('lamp',0,H+1,z,0,H+1,z)
door(0,SZ,2,'Главный вход',True)
F('air',-1,1,NZ,1,3,NZ); add(f'D north 2 0 1 {NZ} Выход на аэродром')
add(f'T 2 2 {NZ+1} ВЫХОД|на аэродром')
for x in (-3,3): add(f'T {x} 2 {SZ-1} ПУНКТ УПРАВЛ.|налево|Аэродром прямо')
add(f'T 2 2 {SZ+1} ФОНД|Главный вход')
for x in (-5,5): add(f'S {x} 4 {SZ+1} south'); B('floodlight','south',x*2,5,SZ+1)
# ---- work and exit points
for x,z in [(52,NZ+1+STEP+13),(14,NZ+1+STEP+13),(-70,NZ+1+2*STEP+13),(70,NZ+1+3*STEP+13)]: add(f'B waypoint_work north {x} 1 {z}')
for x in (-4,4): add(f'B waypoint_exit north {x} 1 {SZ+6}'); add(f'B waypoint_exit north {x} 1 -5')
# ---- site: roads, perimeter, towers, gates
F('road',-5,0,SZ+1,4,0,2); F('line',0,0,SZ+2,0,0,0)
F('road',-100,0,SZ+3,100,0,SZ+10); F('road',-100,0,NZ-11,100,0,NZ-3); F('road',-100,0,NZ-11,-92,0,SZ+10); F('road',92,0,NZ-11,100,0,SZ+10)
F('road',-6,0,-184,6,0,NZ-1); F('line',0,0,-183,0,0,NZ-1)
for x in (-7,7):
    for z in (NZ-6,NZ-20): add(f'B floodlight north {x} 1 {z}')
for x in (-4,4): J('guard',x,NZ-3); J('mtf',x,-183)
x1,x2,z1,z2=-118,118,-210,0
for a,b,c,d in [(x1,z1,x2,z1),(x1,z2,x2,z2),(x1,z1,x1,z2),(x2,z1,x2,z2)]: F('wall_concrete',min(a,c),1,min(b,d),max(a,c),7,max(b,d))
F('air',-5,1,0,4,5,0); add('G south 2 0 1 0 Ворота периметра')
for x in (x1,-60,-14,14,60,x2):
    for z in (z1,z2):
        F('wall_panel_dark',x-1,1,z-1,x+1,10,z+1); add(f'S {x} 11 {z} up')
for x in (x1,x2):
    for z in (-160,-110,-55):
        F('wall_panel_dark',x-1,1,z-1,x+1,10,z+1); add(f'S {x} 11 {z} up')
for x,z,n in [(-8,-3,'Ворота'),(-95,-193,'Аэродром'),(100,-20,'Парковка')]:
    F('wall_concrete',x,1,z-1,x,6,z-1); add(f'C {x} 5 {z} south {n}')
# airfield
F('black',-90,0,-204,90,0,-186)
for x in range(-84,84,10): F('white',x,0,-195,x+4,0,-195)
B('transport_plane','east',55,1,-195)
for x in (-70,-55,-40): B('fighter_jet','north',x,1,-193)
for x in (-105,105):
    F('road',x-7,0,-205,x+7,0,-191); F('white',x-2,0,-201,x-2,0,-195); F('white',x+2,0,-201,x+2,0,-195); F('white',x-1,0,-198,x+1,0,-198); B('helicopter','north',x,1,-198)
# parking
F('road',-90,0,SZ+11,-20,0,-3); F('road',20,0,SZ+11,90,0,-3)
for i,n in enumerate(['car','jeep','car','bus','truck','car','jeep']): B(n,'north',-84+i*10,1,-13)
for i,n in enumerate(['ambulance','fire_truck','apc','apc','excavator','truck','forklift']): B(n,'north',26+i*10,1,-13)
# ---- staff
for i in (-6,6): J('guard',i,-4); J('mtf',i,SZ+4)
mid=lambda r: NZ+1+r*STEP+DEPTH+3
for i in range(8): add(f'N npc_class_d {-72+i*3} 1 {mid(1)}')
for i in range(6): add(f'N npc_guard {-44+i*3} 1 {mid(1)}')
for i in range(3): add(f'N npc_guard {-6+i*6} 1 -6')
for i in range(6): add(f'N npc_scientist {8+i*8} 1 {mid(2)}')
for i in range(5): add(f'N npc_scientist {-56+i*8} 1 {mid(5)}')
for i in range(6): add(f'N npc_mtf {-70+i*3} 1 {mid(3)}')
for i in range(2): add(f'N npc_medic {8+i*4} 1 {mid(3)}')
for i in range(3): add(f'N npc_engineer {44+i*4} 1 {mid(2)}')
# ---- map of rooms: "R floor x1 z1 x2 z2 name"
for r,row in enumerate(PLAN_ROWS):
    z1=NZ+1+r*STEP
    if r==0:
        for n in range(16):
            a=XW[n//2] if n<8 else XE[(n-8)//2]
            left=a+(n%2)*9; add(f'R 1 {left} {z1} {left+(9 if n%2==0 else 10)} {z1+DEPTH} {TITLES[n]}')
    else:
        slots=[(XW[i],XW[i+1]) for i in range(4)]+[(XE[i],XE[i+1]) for i in range(4)]
        rr=['cells',None,None,None]+row[1:] if r==1 else list(row)
        if r==5: rr=rr[:2]+[('ПУНКТ УПРАВЛЕНИЯ',4,'command','x'),None]+rr[4:]; slots[2]=(-42,-4); slots[6]=(42,80)
        for i,(a,b) in enumerate(slots):
            spec=rr[i] if i<len(rr) else None
            if spec=='cells': add(f'R 1 {a} {z1} {a+76} {z1+DEPTH} Камеры D-класса')
            elif spec: add(f'R 1 {a} {z1} {b} {z1+DEPTH} {spec[0]}')
# ---- extra floors: built like the rows of the ground floor, then moved up or down
def shift(line,dy):
    p=line.split(' ')
    at={'F':(3,6),'B':(4,),'C':(2,),'S':(2,),'K':(2,),'T':(2,),'D':(4,),'H':(4,),'G':(4,),'N':(3,),'J':(3,)}.get(p[0],())
    for i in at: p[i]=str(int(p[i])+dy)
    return ' '.join(p)
def level(dy,number,rows):
    start=len(OUT)
    z_first=NZ+1+rows[0][0]*STEP; z_last=NZ+1+rows[-1][0]*STEP+DEPTH+CORR
    F('floor',-43,0,z_first-1,43,0,z_last+1)
    if dy<0: F('air',-42,1,z_first,42,5,z_last)
    for x1,z1,x2,z2 in [(-43,z_first-1,43,z_first-1),(-43,z_last+1,43,z_last+1),(-43,z_first-1,-43,z_last+1),(43,z_first-1,43,z_last+1)]:
        F('wall_concrete',x1,1,z1,x2,H if dy>0 else H-1,z2)
    top=H+1 if dy>0 else H
    if dy>0: F('roof',-43,top,z_first-1,43,top,z_last+1)
    for r,specs in rows:
        z1=NZ+1+r*STEP; z2=z1+DEPTH-1; wall=z2+1; c1=wall+1; c2=c1+CORR-1
        high=H if dy>0 else H-1
        F('floor_steel',-42,0,c1,42,0,c2)
        for (a,b),(name,lv,kind,mat) in zip([(-42,-23),(-23,-4),(4,23),(23,42)],specs):
            mid=(a+b)//2
            for wx in (a,b): F(mat,wx,1,z1,wx,high,wall)
            F(mat,a,1,wall,b,high,wall); F(mat,a,1,z1-1,b,high,z1-1)
            door(mid,wall,lv,name,False); furnish(kind,a+1,z1,b-1,z2); stations(kind,a+1,z1,b-1,z2); side(a+1,z1,b-1,z2,*SIDES.get(kind,((),())))
            for x in range(a+4,b-2,6):
                for z in (z1+3,z1+10): B('ceiling_panel','down',x,high,z)
            add(f'T {mid+2} 2 {c1} {name}|Допуск {lv}'); add(f'C {a+2} {high} {z2} north {name}'); add(f'R {number} {a} {z1} {b} {z1+DEPTH} {name}')
        for x in range(-38,40,8): B('ceiling_panel','down',x,high,c1+2)
        for z in range(z1+4,c2,8): B('ceiling_panel','down',0,high,z)
        add(f'S -20 4 {c1} south'); B('loudspeaker','south',-17,4,c1); add(f'B waypoint_patrol north -24 1 {c1+2}'); add(f'B waypoint_patrol north 24 1 {c1+2}')
        add(f'C -41 {high} {c1+2} east Этаж {number}: коридор')
    for i in range(start,len(OUT)): OUT[i]=shift(OUT[i],dy)
level(H+1,2,[(2,[('Аналитический отдел',3,'office','wall_panel'),('Узел связи',3,'server','wall_panel_dark'),('Кабинет директора',4,'office','wall_red'),('Архив 2',3,'office','wall_panel')]),
             (3,[('Комната отдыха 2',1,'living','wall_panel'),('Буфет',1,'canteen','wall_panel'),('Лаборатория 4',3,'lab','wall_white'),('Лазарет 2',2,'med','wall_white')])])
level(-6,-1,[(2,[('Аварийный реактор',4,'power','wall_hazard'),('Подземный склад',3,'store','wall_concrete'),('Бункер-укрытие',1,'living','wall_concrete'),('Серверный бункер',4,'server','wall_panel_dark')]),
              (3,[('Арсенал МОГ',4,'armory','wall_panel_dark'),('Казарма глубокого резерва',4,'barracks','wall_panel_dark'),('Химическое хранилище',3,'chem','wall_hazard'),('Лаборатория Кетер',5,'lab','wall_red')])])
# ---- stairs in the central corridor: up on the west side, down on the east side
a=NZ+1+3*STEP+DEPTH+3
F('air',-3,H+1,a-6,-2,H+1,a-2)
for k in range(1,H+2): F('stairs_n',-3,k,a-(k-1),-2,k,a-(k-1))
b=a-12
F('air',2,0,b+1,3,0,b+5)
for k in range(1,6):
    F('stairs_n',2,-k,b+k,3,-k,b+k)
# openings from the central corridor into the extra floors are the corridors themselves
add(f'B waypoint_patrol north 0 {H+2} {a-8}'); add(f'B waypoint_patrol north 0 -5 {b+8}')
add(f'T -1 2 {a+2} ЛЕСТНИЦА|на 2 этаж'); add(f'T 1 2 {b-2} ЛЕСТНИЦА|на -1 этаж')
# people who work on the other floors
for row,y,roles in [(2,H+2,('scientist','scientist','guard','engineer')),(3,H+2,('scientist','medic','scientist','guard')),
                    (2,-5,('mtf','guard','engineer','mechanic')),(3,-5,('mtf','mtf','scientist','scientist'))]:
    for i,role in enumerate(roles): add(f'N npc_{role} {-33+i*21} {y} {NZ+1+row*STEP+DEPTH+3}')
for k in range(2): add(f'B site_terminal south {-30+k*14} 1 {NZ+1+5*STEP+12}')
open('src/main/resources/data/scpfacility/base.txt','w').write('\n'.join(OUT)+'\n')

from PIL import Image,ImageDraw
col={'wall_concrete':(70,72,80),'wall_panel':(40,40,48),'wall_panel_dark':(30,30,36),'wall_white':(120,140,170),'wall_red':(200,50,50),'wall_hazard':(230,180,30),'containment_wall':(150,80,200),'reactor_casing':(90,110,100),'reactor_core':(60,255,180),'window_glass':(90,170,230),'cell_glass':(90,230,230),
 'air':(250,250,250),'item':(150,100,60),'glow':(255,190,60),'floor:floor':(215,215,215),'floor:floor_steel':(160,165,175),'floor:road':(90,92,96),'floor:black':(25,25,28),'floor:white':(250,250,250),'floor:line':(230,190,40),'floor:floor_hazard':(230,180,30)}
im=Image.new('RGB',(245*5,220*5),(60,100,60)); d=ImageDraw.Draw(im)
for (x,z),b in PLAN.items(): d.rectangle(((x+122)*5,(z+215)*5,(x+122)*5+4,(z+215)*5+4),fill=col.get(b,(250,250,250)))
im.save('/tmp/plan.png'); print(len(OUT),'lines;',cells,'cells')
