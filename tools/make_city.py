# Writes data/scpfacility/city.txt: a small town with streets, buildings and decor.
# Origin = the middle of the south edge, the town extends to -z (north), y=0 is the ground.
OUT=[]
OX=OZ=0; PAINT={}
def F(b,x1,y1,z1,x2=None,y2=None,z2=None):
    x2=x1 if x2 is None else x2; y2=y1 if y2 is None else y2; z2=z1 if z2 is None else z2
    b=PAINT.get(b,b)
    OUT.append(f'F {b} {min(x1,x2)+OX} {min(y1,y2)} {min(z1,z2)+OZ} {max(x1,x2)+OX} {max(y1,y2)} {max(z1,z2)+OZ}')
def B(n,f,x,y,z): OUT.append(f'B {n} {f} {x+OX} {y} {z+OZ}')
def T(x,y,z,text): OUT.append(f'T {x+OX} {y} {z+OZ} {text}')
def V(x,z,y=1): OUT.append(f'E villager {x+OX} {y} {z+OZ}')

X1,X2,Z1,Z2=-66,66,-116,-2
def ground():
    OUT.append(f'A {X1+OX} {Z1+OZ} {X2+OX} {Z2+OZ} 45')
    F('mc:grass_block',X1,0,Z1,X2,0,Z2)
def lamp(x,z):
    F('mc:cobblestone_wall',x,1,z,x,4,z); F('mc:sea_lantern',x,5,z); F('mc:smooth_stone_slab',x,6,z)
def streets(NS,EW=(-36,-76)):
    # ---- streets: sidewalk, road, centre line, crossings, lamps
    for x in NS: F('sidewalk',x-5,0,Z1,x+5,0,Z2)
    for z in EW: F('sidewalk',X1,0,z-5,X2,0,z+5)
    for x in NS: F('asphalt',x-3,0,Z1,x+3,0,Z2)
    for z in EW: F('asphalt',X1,0,z-3,X2,0,z+3)
    for x in NS: F('asphalt_dash_z',x,0,Z1,x,0,Z2)
    for z in EW: F('asphalt_dash_x',X1,0,z,X2,0,z)
    for x in NS:
        for z in EW:
            F('asphalt',x-3,0,z-3,x+3,0,z+3)
            for dz in (-5,4): F('crosswalk_z',x-3,0,z+dz,x+3,0,z+dz+1)
            for dx in (-5,4): F('crosswalk_x',x+dx,0,z-3,x+dx+1,0,z+3)
    for x in NS:
        for z in (-8,-22,-50,-62,-90,-104):
            lamp(x-4,z); lamp(x+4,z-6)
    for x,z in [(-33,-31),(3,-31),(33,-41),(-3,-71),(39,-81)]: B('bench','south',x+3,1,z); B('trash_bin','south',x+5,1,z)


# ---- a building: floors, walls with windows, lit ceilings, a ladder, a door to the south
def building(x1,z1,x2,z2,wall,floors,roof='mc:smooth_stone',trim='mc:stone_bricks',h=4,floor='mc:oak_planks',door=True):
    mid=(x1+x2)//2
    for n in range(floors):
        y=n*h
        F(floor if n==0 else 'mc:spruce_planks',x1,y,z1,x2,y,z2)
        for a,b,c,d in [(x1,z1,x2,z1),(x1,z2,x2,z2),(x1,z1,x1,z2),(x2,z1,x2,z2)]:
            F(wall,a,y+1,b,c,y+h-1,d)
            F(trim,a,y+h,b,c,y+h,d)
        for x in range(x1+2,x2-1,3):
            for z in (z1,z2): F('mc:light_blue_stained_glass',x,y+2,z,x+1,y+h-1,z)
        for z in range(z1+2,z2-1,3):
            for x in (x1,x2): F('mc:light_blue_stained_glass',x,y+2,z,x,y+h-1,z+1)
    top=floors*h
    F(roof,x1,top,z1,x2,top,z2)
    for a,b,c,d in [(x1,z1,x2,z1),(x1,z2,x2,z2),(x1,z1,x1,z2),(x2,z1,x2,z2)]: F(trim,a,top+1,b,c,top+1,d)
    for n in range(floors):
        for x in range(x1+3,x2-1,5):
            for z in range(z1+3,z2-1,5): F('mc:glowstone',x,(n+1)*h,z)
    if floors>1: F('mc:ladder[facing=south]',x1+1,1,z1+1,x1+1,(floors-1)*h+1,z1+1)
    if door:
        F('mc:air',mid,1,z2,mid+1,2,z2)
        F('mc:oak_door[facing=north,half=lower,hinge=left]',mid,1,z2); F('mc:oak_door[facing=north,half=upper,hinge=left]',mid,2,z2)
        F('mc:oak_door[facing=north,half=lower,hinge=right]',mid+1,1,z2); F('mc:oak_door[facing=north,half=upper,hinge=right]',mid+1,2,z2)
        F('mc:smooth_stone_slab',mid-1,3,z2+1,mid+2,3,z2+1)
def name(x1,x2,z,text,y=4): T((x1+x2)//2-1,y,z+1,text)
def tree(x,z,leaf='oak'):
    F(f'mc:{leaf}_log',x,1,z,x,4,z)
    F(f'mc:{leaf}_leaves[persistent=true]',x-2,4,z-2,x+2,5,z+2); F(f'mc:{leaf}_leaves[persistent=true]',x-1,6,z-1,x+1,6,z+1)
    F(f'mc:{leaf}_log',x,4,z,x,5,z)
def row(items,x1,x2,z,facing='south',y=1,gap=3):
    for i,x in enumerate(range(x1,x2+1,gap)): B(items[i%len(items)],facing,x,y,z)

def house(x1,z1,x2,z2,wall,roofblock):
    building(x1,z1,x2,z2,wall,1,roof=roofblock,trim='mc:oak_log')
    for i in range(1,4): F(roofblock,x1+i,4+i,z1+i,x2-i,4+i,z2-i)
    B('sofa','south',x1+2,1,z1+1); B('bunk_bed','north',x2-2,1,z1+2); B('office_table','south',x1+2,1,z1+4); B('fridge','south',x2-4,1,z1+1)
def town(offices,flats,entrance=False):
    ground()
    streets((-36,0,36))
    # ======== south row: z -30..-8
    # gas station
    F('asphalt',-62,0,-30,-42,0,-8)
    for x in (-58,-46): F('mc:iron_block',x,1,-18,x,5,-18)
    F('mc:red_concrete',-60,6,-22,-44,6,-14); F('mc:glowstone',-55,6,-18); F('mc:glowstone',-49,6,-18)
    for x in (-55,-49): F('mc:red_concrete',x,1,-18,x,2,-18); F('mc:lever[face=floor]',x,3,-18)
    building(-62,-30,-52,-24,'mc:white_concrete',1,trim='mc:red_concrete'); name(-62,-52,-24,'АЗС|СИТИ-ТОПЛИВО')
    row(['vending_machine','fridge','shelf'],-60,-54,-29,gap=2)
    B('car','east',-52,1,-16); B('truck','west',-48,1,-11); F('mc:barrel',-44,1,-29,-43,2,-28)
    # supermarket
    F('sidewalk',-30,0,-30,-6,0,-8)
    building(-29,-30,-7,-14,'mc:bricks',1,floor='floor_tile'); name(-29,-7,-14,'СУПЕРМАРКЕТ|ПРОДУКТЫ 24/7')
    for z in (-27,-23,-19): row(['shelf','shelf','crate'],-26,-12,z,gap=2)
    row(['fridge'],-27,-9,-29,gap=2); row(['office_table'],-13,-9,-16,gap=2); B('computer','north',-13,2,-16)
    F('mc:hay_block',-27,1,-17,-26,1,-16); F('mc:melon',-24,1,-16); F('mc:pumpkin',-23,1,-16)
    B('car','north',-25,1,-10); B('jeep','north',-10,1,-10)
    # cafe with a terrace
    F('mc:smooth_stone',6,0,-30,30,0,-8)
    building(7,-30,23,-20,'mc:terracotta',1,trim='mc:dark_oak_planks'); name(7,23,-20,'КАФЕ|«У АНОМАЛИИ»')
    row(['office_table'],9,21,-26,gap=4); row(['office_chair'],9,21,-25,'north',gap=4); row(['vending_machine','fridge','sink'],9,15,-29,gap=3)
    for x in (9,14,19,24):
        B('office_table','south',x,1,-14); B('office_chair','east',x-1,1,-14); B('office_chair','west',x+1,1,-14)
        F('mc:oak_fence',x,2,-14); F('mc:red_carpet',x-1,4,-15,x+1,4,-13); F('mc:red_wool',x,3,-14)
    for x in (7,12,17,22,28): B('potted_plant','south',x,1,-9)
    V(14,-11); V(21,-17)
    # two small houses with gardens
    house(43,-30,51,-20,'mc:oak_planks','mc:dark_oak_planks'); house(54,-30,62,-20,'mc:birch_planks','mc:red_concrete')
    for a,b in [(42,52),(53,63)]:
        F('mc:oak_fence',a,1,-9,a+3,1,-9); F('mc:oak_fence',b-4,1,-9,b,1,-9)
        for x in range(a+1,b,2): F('mc:poppy' if x%4 else 'mc:dandelion',x,1,-12)
    tree(45,-15,'birch'); tree(60,-15,'oak'); V(52,-14)

    # ======== middle row: z -70..-42
    # hospital with a helicopter on the roof
    F('sidewalk',-62,0,-70,-42,0,-42)
    building(-62,-70,-42,-50,'mc:white_concrete',3,trim='mc:light_gray_concrete',floor='floor_tile'); name(-62,-42,-50,'БОЛЬНИЦА|приёмный покой',5)
    F('mc:red_concrete',-53,9,-50,-52,11,-50); F('mc:red_concrete',-54,10,-50,-51,10,-50)
    for y in (1,5,9):
        for x in (-59,-55,-48,-45): B('medical_bed','north',x,y,-66)
        B('first_aid','south',-57,y+1,-69); row(['filing_cabinet','sink'],-50,-46,-69,gap=2)
    B('helicopter','south',-52,13,-60); F('mc:yellow_concrete',-57,12,-65,-47,12,-55); F('mc:gray_concrete',-56,12,-64,-48,12,-56)
    B('ambulance','east',-56,1,-45); B('ambulance','east',-46,1,-45)
    # central park with a fountain
    F('mc:grass_block',-30,0,-70,-6,0,-42)
    F('mc:gravel',-19,0,-70,-17,0,-42); F('mc:gravel',-30,0,-57,-6,0,-55)
    F('mc:stone_bricks',-22,1,-60,-14,1,-52); F('mc:water',-21,1,-59,-15,1,-53)
    F('mc:chiseled_stone_bricks',-18,1,-56,-18,3,-56); F('mc:sea_lantern',-18,4,-56)
    for x,z in [(-26,-66),(-10,-66),(-26,-46),(-10,-46)]: tree(x,z)
    for x in (-24,-12):
        B('bench','south',x,1,-59); B('bench','north',x,1,-53); lamp(x,-63); lamp(x,-49)
    for x in range(-29,-6,3):
        F('mc:poppy',x,1,-69); F('mc:blue_orchid',x,1,-43)
    V(-20,-48); V(-12,-58); V(-25,-55)
    # business centre, the tallest
    F('mc:smooth_stone',6,0,-70,30,0,-42)
    building(8,-68,28,-48,'mc:light_gray_concrete',offices,trim='mc:gray_concrete',floor='floor_tile'); name(8,28,-48,'БИЗНЕС-ЦЕНТР|«ПРОМЕТЕЙ»')
    for n in range(offices):
        y=n*4+1
        for z in (-64,-58): row(['office_table'],12,24,z,y=y,gap=4); row(['computer'],12,24,z,y=y+1,gap=4); row(['office_chair'],12,24,z+1,'north',y=y,gap=4)
        B('water_cooler','south',26,y,-67)
    F('mc:iron_block',18,offices*4+2,-58,18,offices*4+8,-58); F('mc:redstone_block',18,offices*4+9,-58)
    for x in (9,13,23,27): B('potted_plant','south',x,1,-45)
    # police station
    F('asphalt',42,0,-70,62,0,-42)
    building(43,-70,61,-56,'mc:blue_concrete',2,trim='mc:white_concrete',floor='floor_tile'); name(43,61,-56,'ПОЛИЦИЯ|02')
    row(['office_table'],47,57,-64,gap=5); row(['computer'],47,57,-64,y=2,gap=5); row(['office_chair'],47,57,-63,'north',gap=5)
    row(['locker'],45,59,-69,y=5,gap=2)
    for x in (54,57,60): F('mc:iron_bars',x,1,-69,x,3,-66)
    F('mc:iron_bars',55,1,-66,56,3,-66)
    for x in (46,52,58): B('car','north',x,1,-48)
    B('road_barrier','south',43,1,-43); B('road_barrier','south',61,1,-43)

    # ======== north row: z -108..-82
    # school with a playground
    F('mc:grass_block',-62,0,-114,-42,0,-82)
    building(-62,-114,-42,-98,'mc:yellow_concrete',2,trim='mc:white_concrete'); name(-62,-42,-98,'ШКОЛА №19|добро пожаловать')
    for y in (1,5):
        for z in (-110,-106): row(['office_table'],-58,-46,z,y=y,gap=4); row(['office_chair'],-58,-46,z+1,'north',y=y,gap=4)
        B('whiteboard','south',-52,y+1,-113)
    F('mc:sand',-60,0,-94,-52,0,-86)
    F('mc:oak_fence',-50,1,-92,-50,3,-92); F('mc:oak_fence',-45,1,-92,-45,3,-92); F('mc:oak_planks',-50,4,-92,-45,4,-92)
    F('mc:red_concrete',-58,1,-90,-57,1,-89); F('mc:blue_concrete',-56,2,-90,-55,2,-89); F('mc:yellow_concrete',-54,1,-90,-54,1,-89)
    for x in (-59,-45): tree(x,-84,'oak')
    V(-55,-88); V(-48,-87)
    # apartment block
    F('mc:smooth_stone',-30,0,-114,-6,0,-82)
    building(-29,-112,-7,-96,'mc:bricks',flats,trim='mc:polished_andesite'); name(-29,-7,-96,'ЖИЛОЙ ДОМ|Лесная, 5')
    for n in range(flats):
        y=n*4+1
        for x in (-25,-19,-13): B('bunk_bed','north',x,y,-109); B('sofa','south',x+2,y,-110)
        row(['office_table'],-24,-10,-100,y=y,gap=6); B('fridge','south',-9,y,-111)
    for x in (-26,-20,-14,-8): B('bench','south',x,1,-92); tree(x,-86,'birch')
    V(-18,-90)
    # fire station
    F('asphalt',6,0,-114,30,0,-82)
    building(7,-112,29,-96,'mc:red_concrete',1,h=7,trim='mc:white_concrete',floor='mc:smooth_stone',door=False); name(7,29,-96,'ПОЖАРНАЯ ЧАСТЬ|01',6)
    for x in (10,21): F('mc:air',x,1,-96,x+5,4,-96); B('fire_truck','south',x+3,1,-103)
    row(['locker','fire_cabinet'],9,27,-111,gap=2)
    F('mc:red_concrete',27,8,-111,28,14,-110); F('mc:glowstone',27,15,-111,28,15,-110)
    # construction site with a crane, and a parking lot
    F('mc:coarse_dirt',42,0,-114,62,0,-96)
    for x in (44,50,56):
        for z in (-112,-104): F('mc:iron_block',x,1,z,x,7,z)
    F('mc:smooth_stone',44,4,-112,56,4,-104); F('mc:smooth_stone',44,8,-112,50,8,-104)
    F('mc:yellow_concrete',60,1,-100,60,20,-100); F('mc:yellow_concrete',46,21,-100,62,21,-100); F('mc:iron_bars',48,14,-100,48,20,-100); F('mc:iron_block',48,13,-100)
    B('excavator','south',47,1,-99); B('forklift','west',55,1,-101); B('truck','west',53,1,-108)
    F('mc:barrel',58,1,-112,61,2,-110); F('mc:hay_block',57,1,-106,58,1,-106)
    for x in range(43,62,3): B('road_barrier','south',x,1,-95)
    F('asphalt',42,0,-93,62,0,-82)
    for x in range(43,62,5): F('marking_white',x,0,-93,x,0,-86)
    for x,n in [(45,'car'),(50,'bus'),(55,'jeep'),(60,'car')]: B(n,'north',x,1,-89)
    # a bus stop and the sign at the entrance
    F('mc:glass',7,1,-6,14,3,-6); F('mc:smooth_stone_slab',7,4,-7,14,4,-5); row(['bench'],9,13,-5,gap=2); B('bus','east',20,1,-35)
    if entrance:
        F('mc:stone_bricks',-9,1,-4,-7,4,-4); T(-8,3,-3,'ГОРОД|СЕВЕРНЫЙ|население: растёт')
    for x in range(-62,63,8):
        if all(abs(x-c)>6 for c in (-36,0,36)): tree(x,-4)
    V(-3,-12); V(3,-60); V(-33,-90); V(39,-20)

def stadium():
    ground()
    streets((-36,36))
    F('sidewalk',-5,0,-116,5,0,-82); F('asphalt',-3,0,-116,3,0,-79); F('asphalt_dash_z',0,0,-116,0,0,-82)
    # the pitch with goals, stands and floodlights
    F('mc:green_concrete',-24,0,-68,24,0,-44)
    F('marking_white',0,0,-68,0,0,-44); F('marking_white',-24,0,-68,24,0,-68); F('marking_white',-24,0,-44,24,0,-44)
    for x in (-24,24): F('marking_white',x,0,-68,x,0,-44)
    for x in (-23,23):
        F('mc:white_concrete',x,1,-59,x,3,-59); F('mc:white_concrete',x,1,-53,x,3,-53); F('mc:white_concrete',x,3,-59,x,3,-53)
    for i in range(4):
        F('mc:stone_bricks',-22,1+i,-69-i if i<2 else -70,22,1+i,-70)
    for i,c in enumerate(['red','yellow','blue']):
        F(f'mc:{c}_concrete',-22,1+i,-43+i,22,1+i,-43+i)
    for x in (-28,28):
        for z in (-69,-43):
            F('mc:iron_block',x,1,z,x,11,z); F('mc:sea_lantern',x-1,12,z,x+1,13,z)
    for x,z in [(-6,-56),(7,-50),(0,-62),(12,-60)]: V(x,z)
    # a lake with a wooden pier, and gardens
    for x1,x2 in [(-29,-8),(8,29)]:
        F('mc:sand',x1,0,-112,x2,0,-84); F('mc:water',x1+2,0,-110,x2-2,0,-86)
        F('mc:oak_planks',(x1+x2)//2-1,1,-90,(x1+x2)//2+1,1,-84)
        B('bench','north',(x1+x2)//2+4,1,-83); tree(x1,-115); tree(x2,-115,'birch')
    for x in range(-58,63,8):
        if all(abs(x-c)>7 for c in (-36,36)):
            for z in (-14,-22): tree(x,z,'birch' if x%16 else 'oak')
            if abs(x)>42: tree(x,-100); tree(x,-60,'birch')
    for x in range(-28,29,7): B('bench','south',x,1,-10); F('mc:poppy',x+2,1,-18); F('mc:cornflower',x+4,1,-26)

# six districts, two rows of three, each painted a little differently
def paint(bricks,office,roof1,roof2):
    return {'mc:bricks':bricks,'mc:light_gray_concrete':office,'mc:dark_oak_planks':roof1,'mc:birch_planks':roof2}
for ox,oz,colours,offices,flats,entrance in [
    (0,0,{},7,5,True),
    (-133,0,paint('mc:cyan_terracotta','mc:cyan_concrete','mc:spruce_planks','mc:oak_planks'),5,6,False),
    (133,0,paint('mc:orange_terracotta','mc:white_concrete','mc:acacia_planks','mc:jungle_planks'),9,4,False),
    (0,-115,paint('mc:green_terracotta','mc:black_concrete','mc:nether_bricks','mc:birch_planks'),8,7,False),
    (-133,-115,paint('mc:light_gray_terracotta','mc:brown_concrete','mc:dark_prismarine','mc:stripped_oak_wood'),6,4,False)]:
    OX,OZ,PAINT=ox,oz,colours
    town(offices,flats,entrance)
OX,OZ,PAINT=133,-115,{}
stadium()

open('src/main/resources/data/scpfacility/city.txt','w').write('\n'.join(OUT)+'\n')
print(len(OUT),'lines')
