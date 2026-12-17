"""Builds data/src/main/assets/foods.json, the app's starter food list.

IMPORTANT: these are APPROXIMATE typical values per everyday portion, for testing.
Every item is marked approximate=true. Before real users rely on them, a dietitian
should check each one against published food composition tables (for example
USDA FoodData Central and the Indian Food Composition Tables 2017) and record the
exact source. See docs/nutrition-spec.md, section 3.

Columns: id, name, aliases, category, portion, kcal, protein g, carbs g, fat g, sugar g, salt g,
meat (none|chicken|beef|lamb|fish|egg|pork), allergens, contains onion/garlic/potato (for Jain diets)
"""
import json, pathlib

F = [
# South Asian
("rice_cup","Plain rice","chawal,white rice,steamed rice","South Asian","1 cup (160 g)",205,4.2,45,0.4,0.1,0.0,"none","",False),
("rice_plate","Plain rice, full plate","chawal,white rice","South Asian","1 plate (300 g)",390,8,85,0.8,0.2,0.0,"none","",False),
("roti","Roti / chapati","phulka,chapati,roti","South Asian","1 roti (40 g)",120,3.5,20,3,0.5,0.3,"none","gluten",False),
("paratha","Paratha, plain","parantha,paratha","South Asian","1 paratha (80 g)",260,5,36,10,1,0.6,"none","gluten,dairy",False),
("aloo_paratha","Aloo paratha","potato paratha","South Asian","1 paratha (120 g)",300,6,42,12,2,0.9,"none","gluten,dairy",True),
("naan","Naan","nan","South Asian","1 naan (90 g)",260,8,45,5,3,1.0,"none","gluten,dairy",False),
("puri","Puri","poori","South Asian","1 puri (25 g)",100,2,11,5.5,0.3,0.1,"none","gluten",False),
("dal","Dal (lentil curry)","daal,dal tadka,dal fry,lentils","South Asian","1 bowl (200 g)",230,12,28,8,3,1.2,"none","",True),
("dal_makhani","Dal makhani","black dal,maa ki dal","South Asian","1 bowl (200 g)",330,12,30,18,4,1.4,"none","dairy",True),
("chana_masala","Chana masala (chickpea curry)","chole,chickpeas","South Asian","1 bowl (200 g)",300,13,40,10,6,1.4,"none","",True),
("rajma","Rajma (kidney bean curry)","kidney beans","South Asian","1 bowl (200 g)",280,13,38,8,5,1.3,"none","",True),
("chicken_curry","Chicken curry","murgh curry,chicken salan,chicken masala","South Asian","1 bowl (250 g)",360,30,10,22,4,1.8,"chicken","",True),
("butter_chicken","Butter chicken","murgh makhani","South Asian","1 bowl (250 g)",450,30,12,32,7,2.0,"chicken","dairy",True),
("chicken_biryani","Chicken biryani","biriyani,biryani","South Asian","1 plate (350 g)",600,28,75,20,3,2.2,"chicken","dairy",True),
("mutton_biryani","Mutton biryani","lamb biryani,gosht biryani","South Asian","1 plate (350 g)",680,30,72,28,3,2.2,"lamb","dairy",True),
("veg_biryani","Vegetable biryani","veg biryani,pulao","South Asian","1 plate (350 g)",480,10,75,15,5,2.0,"none","dairy",True),
("mutton_curry","Mutton curry","gosht,lamb curry,mutton salan","South Asian","1 bowl (250 g)",420,30,8,30,3,1.8,"lamb","",True),
("fish_curry","Fish curry","machli,fish masala","South Asian","1 bowl (250 g)",300,26,8,18,3,1.8,"fish","fish",True),
("egg_curry","Egg curry (2 eggs)","anda curry","South Asian","1 bowl (250 g)",300,15,10,22,4,1.5,"egg","egg",True),
("paneer_butter_masala","Paneer butter masala","paneer makhani,shahi paneer","South Asian","1 bowl (250 g)",450,16,14,36,7,1.8,"none","dairy",True),
("palak_paneer","Palak paneer","saag paneer,spinach paneer","South Asian","1 bowl (250 g)",330,16,10,25,3,1.5,"none","dairy",True),
("aloo_gobi","Aloo gobi","potato cauliflower","South Asian","1 bowl (200 g)",200,4,22,11,5,1.0,"none","",True),
("mixed_veg","Mixed vegetable sabzi","sabzi,subzi,bhaji","South Asian","1 bowl (200 g)",180,4,18,10,6,1.0,"none","",True),
("bhindi","Bhindi (okra) fry","okra,lady finger","South Asian","1 bowl (150 g)",170,3,12,12,4,0.9,"none","",True),
("samosa","Samosa","samosa","South Asian","1 samosa (90 g)",260,4,28,15,2,0.6,"none","gluten",True),
("pakora","Pakora","pakoda,bhaji","South Asian","4 pieces (80 g)",230,6,20,14,2,0.6,"none","",True),
("idli","Idli","idly","South Asian","2 idli (120 g)",160,5,33,0.5,0.5,0.6,"none","",False),
("dosa","Dosa, plain","dosai","South Asian","1 dosa (100 g)",170,4,28,4,1,0.6,"none","",False),
("masala_dosa","Masala dosa","dosa","South Asian","1 dosa (200 g)",380,7,55,15,3,1.2,"none","",True),
("sambar","Sambar","sambhar","South Asian","1 bowl (200 g)",150,7,20,4,4,1.2,"none","",True),
("upma","Upma","uppuma","South Asian","1 bowl (200 g)",250,6,38,8,2,1.0,"none","gluten",True),
("poha","Poha","aval,flattened rice","South Asian","1 bowl (200 g)",270,5,45,8,3,0.8,"none","peanut",True),
("khichdi","Khichdi","khichri","South Asian","1 bowl (250 g)",300,10,50,6,1,1.0,"none","",False),
("dahi","Yoghurt / dahi","curd,yogurt,dahi","South Asian","1 cup (150 g)",90,5,7,5,7,0.1,"none","dairy",False),
("raita","Raita","raita","South Asian","1 bowl (100 g)",70,3,5,4,4,0.4,"none","dairy",True),
("lassi","Lassi, sweet","sweet lassi","South Asian","1 glass (250 ml)",220,8,35,6,33,0.3,"none","dairy",False),
("gulab_jamun","Gulab jamun","gulab jamun","South Asian","2 pieces (80 g)",300,4,45,12,35,0.2,"none","dairy,gluten",False),
("jalebi","Jalebi","jilebi","South Asian","50 g",230,2,35,10,25,0.1,"none","gluten",False),
("kheer","Kheer (rice pudding)","payasam,rice pudding","South Asian","1 bowl (150 g)",250,7,38,8,25,0.2,"none","dairy",False),
("haleem","Haleem","haleem","South Asian","1 bowl (250 g)",350,25,30,14,3,1.6,"lamb","gluten",True),
("nihari","Nihari","nihari","South Asian","1 bowl (250 g)",450,30,10,32,2,2.0,"beef","",True),
("chicken_tikka","Chicken tikka","tikka","South Asian","6 pieces (150 g)",250,35,4,10,2,1.5,"chicken","dairy",True),
("tandoori_chicken","Tandoori chicken","tandoori","South Asian","1 leg (200 g with bone)",260,30,4,14,2,1.4,"chicken","dairy",True),
("seekh_kebab","Seekh kebab","kabab,kebab","South Asian","2 kebabs (120 g)",300,20,4,23,1,1.4,"lamb","",True),
("chole_bhature","Chole bhature","chole bhature","South Asian","1 plate",650,18,80,30,8,2.5,"none","gluten,dairy",True),
("pav_bhaji","Pav bhaji","pav bhaji","South Asian","1 plate",500,12,65,22,10,2.5,"none","gluten,dairy",True),
("vada_pav","Vada pav","wada pav","South Asian","1 vada pav",300,6,40,13,4,1.2,"none","gluten",True),
("maggi","Instant noodles (Maggi)","maggi,noodles","South Asian","1 pack (70 g dry)",310,7,43,12,2,2.4,"none","gluten",True),
("boiled_egg","Boiled egg","anda,egg","Eggs and dairy","1 egg (50 g)",78,6.3,0.6,5.3,0.6,0.15,"egg","egg",False),
("omelette","Omelette (2 eggs)","omelet,anda","Eggs and dairy","2 eggs",190,13,2,15,1,0.8,"egg","egg",True),
("egg_bhurji","Egg bhurji (2 eggs)","scrambled eggs,anda bhurji","Eggs and dairy","2 eggs",220,13,5,16,2,1.0,"egg","egg",True),
# Arab and Gulf
("chicken_shawarma","Chicken shawarma wrap","shawarma,shawerma","Arab","1 wrap (250 g)",550,30,50,25,4,2.6,"chicken","gluten,sesame",True),
("beef_shawarma","Beef shawarma wrap","meat shawarma","Arab","1 wrap (250 g)",600,30,50,30,4,2.6,"beef","gluten,sesame",True),
("shawarma_plate","Shawarma plate with fries","shawarma platter","Arab","1 plate",850,45,70,42,6,3.5,"chicken","gluten,sesame",True),
("falafel","Falafel","taameya","Arab","4 pieces (80 g)",270,11,25,15,1,0.8,"none","sesame",True),
("falafel_wrap","Falafel wrap","falafel sandwich","Arab","1 wrap",520,16,60,24,5,2.2,"none","gluten,sesame",True),
("hummus","Hummus","houmous,hommos","Arab","4 tablespoons (100 g)",170,8,14,10,0.3,0.7,"none","sesame",True),
("mutabal","Mutabal / moutabal","baba ganoush","Arab","100 g",140,3,8,11,3,0.6,"none","sesame",True),
("khubz","Arabic bread (khubz)","pita,arabic bread,khubus","Arab","1 bread (60 g)",165,5.5,33,0.7,1,0.6,"none","gluten",False),
("manakish_zaatar","Manakish, zaatar","manakeesh,manousheh","Arab","1 piece (130 g)",400,9,50,18,3,1.6,"none","gluten,sesame",False),
("manakish_cheese","Manakish, cheese","cheese manakeesh","Arab","1 piece (130 g)",450,16,48,21,3,2.0,"none","gluten,dairy",False),
("chicken_machboos","Chicken machboos","majboos,kabsa","Arab","1 plate",650,35,80,20,3,2.4,"chicken","",True),
("chicken_mandi","Chicken mandi","mandi","Arab","1 plate",700,40,85,22,2,2.4,"chicken","",True),
("lamb_mandi","Lamb mandi","laham mandi","Arab","1 plate",800,40,85,32,2,2.4,"lamb","",True),
("harees","Harees","harees","Arab","1 bowl (250 g)",300,18,35,9,1,1.0,"chicken","gluten,dairy",False),
("fattoush","Fattoush salad","fattoush","Arab","1 bowl",180,3,18,11,5,1.0,"none","gluten",True),
("tabbouleh","Tabbouleh","tabouli","Arab","1 bowl (150 g)",180,3,15,13,2,0.6,"none","gluten",True),
("foul","Foul medames","ful,fava beans","Arab","1 bowl (200 g)",250,13,30,9,2,1.2,"none","",True),
("labneh","Labneh","labna","Arab","2 tablespoons (60 g)",100,5,3,7,3,0.4,"none","dairy",False),
("grilled_chicken","Grilled chicken, half","shawaya,farooj","Arab","half chicken (300 g with bone)",450,55,2,25,0,2.0,"chicken","",True),
("kofta","Kofta","kufta","Arab","3 pieces (150 g)",380,22,6,30,1,1.4,"lamb","",True),
("grilled_fish","Grilled fish","samak,fish","Arab","1 fillet (150 g)",230,33,0,10,0,0.8,"fish","fish",False),
("kunafa","Kunafa","knafeh","Arab","1 piece (120 g)",450,9,50,24,30,0.6,"none","dairy,gluten,tree_nut",False),
("luqaimat","Luqaimat","lugaimat","Arab","5 pieces",250,3,35,11,18,0.3,"none","gluten",False),
("dates","Dates","tamar,khajoor","Arab","3 dates (24 g)",70,0.6,18,0,16,0,"none","",False),
# Fast food
("beef_burger","Beef burger","hamburger,burger","Fast food","1 burger",500,25,40,25,8,2.0,"beef","gluten,dairy,sesame",True),
("chicken_burger","Chicken burger","chicken sandwich","Fast food","1 burger",450,22,45,20,6,2.0,"chicken","gluten,egg,sesame",False),
("zinger","Spicy fried chicken burger (zinger)","zinger","Fast food","1 burger",550,26,48,26,6,2.4,"chicken","gluten,egg",False),
("fries","French fries, medium","chips,fries","Fast food","1 medium (117 g)",365,4,48,17,0.3,0.6,"none","",True),
("fried_chicken","Fried chicken","broast,kfc","Fast food","2 pieces",500,36,16,32,0,2.2,"chicken","gluten",False),
("pizza_cheese","Pizza, cheese","margherita","Fast food","1 slice",285,12,36,10,4,1.4,"none","gluten,dairy",False),
("pizza_pepperoni","Pizza, beef pepperoni","pepperoni","Fast food","1 slice",310,13,35,13,4,1.7,"beef","gluten,dairy",False),
("club_sandwich","Club sandwich","club","Fast food","1 sandwich",550,30,45,28,6,2.5,"chicken","gluten,egg,dairy",False),
("nuggets","Chicken nuggets","nuggets","Fast food","6 pieces",270,14,16,17,0,0.9,"chicken","gluten",False),
("chicken_sub","Chicken sub sandwich","subway,sub","Fast food","6 inch",400,25,45,12,6,1.8,"chicken","gluten",True),
("cup_noodles","Cup noodles","instant noodles","Fast food","1 cup",290,6,38,13,2,2.5,"none","gluten",True),
# Breakfast and bakery
("white_bread","White bread","toast,bread","Breakfast and bakery","1 slice (30 g)",75,2.5,14,1,1.5,0.3,"none","gluten",False),
("brown_bread","Brown bread","wholemeal,whole wheat bread","Breakfast and bakery","1 slice (30 g)",70,3.5,12,1,1.5,0.3,"none","gluten",False),
("oats","Oats with milk","oatmeal,porridge","Breakfast and bakery","1 bowl",250,10,38,6,12,0.2,"none","dairy,gluten",False),
("cornflakes","Cornflakes with milk","cereal","Breakfast and bakery","1 bowl",230,8,40,4,17,0.6,"none","dairy",False),
("cheese_slice","Cheese slice","cheese","Eggs and dairy","1 slice (20 g)",60,3.5,1,5,1,0.5,"none","dairy",False),
("peanut_butter","Peanut butter","peanut butter","Breakfast and bakery","1 tablespoon (16 g)",95,4,3,8,1.5,0.1,"none","peanut",False),
("croissant","Croissant","croissant","Breakfast and bakery","1 croissant",230,5,26,12,6,0.6,"none","gluten,dairy,egg",False),
("biscuits","Biscuits","cookies,biscuit","Breakfast and bakery","4 biscuits (40 g)",190,3,28,8,10,0.3,"none","gluten",False),
("cake","Cake","cake","Breakfast and bakery","1 slice",350,4,50,15,35,0.4,"none","gluten,egg,dairy",False),
("milk","Milk, full fat","milk,doodh","Eggs and dairy","1 glass (250 ml)",150,8,12,8,12,0.25,"none","dairy",False),
("laban","Laban (buttermilk)","laban,chaas,buttermilk","Eggs and dairy","1 glass (250 ml)",110,8,12,4,12,0.4,"none","dairy",False),
# Fruit
("banana","Banana","kela,mauz","Fruit","1 medium",105,1.3,27,0.4,14,0,"none","",False),
("apple","Apple","seb,tuffah","Fruit","1 medium",95,0.5,25,0.3,19,0,"none","",False),
("orange","Orange","santra,burtuqal","Fruit","1 medium",62,1.2,15,0.2,12,0,"none","",False),
("mango","Mango","aam","Fruit","1 cup (165 g)",100,1.4,25,0.6,23,0,"none","",False),
("watermelon","Watermelon","tarbooz,batikh","Fruit","2 cups (300 g)",85,1.7,22,0.4,18,0,"none","",False),
("grapes","Grapes","angoor,inab","Fruit","1 cup (150 g)",105,1.1,27,0.2,23,0,"none","",False),
# Snacks
("crisps","Potato crisps","chips,lays","Snacks","1 small bag (30 g)",160,2,15,10,0.2,0.4,"none","",True),
("chocolate","Chocolate bar","chocolate,dairy milk","Snacks","1 bar (50 g)",260,3.5,30,14,27,0.1,"none","dairy",False),
("peanuts","Peanuts","moongphali,groundnuts","Snacks","1 handful (30 g)",170,7.5,5,14,1,0.1,"none","peanut",False),
("mixed_nuts","Mixed nuts","nuts,badam,kaju","Snacks","1 handful (30 g)",180,5,6,16,1.5,0.1,"none","tree_nut",False),
("sweet_corn","Sweet corn cup","corn,bhutta","Snacks","1 cup",130,4,28,2,5,0.3,"none","",False),
]

out = []
for (i,n,al,cat,por,kcal,p,c,f,s,salt,meat,allergens,root) in F:
    out.append(dict(id=i,name=n,aliases=al,category=cat,portion=por,kcal=kcal,protein=p,carbs=c,fat=f,
        sugar=s,salt=salt,meat=meat,allergens=allergens,rootVeg=root,approximate=True,
        source="Approximate typical value. To be checked against published food composition tables (USDA FoodData Central, Indian Food Composition Tables 2017)."))
ids=[o['id'] for o in out]; assert len(ids)==len(set(ids)), "duplicate id"
for o in out:
    # Energy should roughly match protein×4 + carbs×4 + fat×9.
    est=o['protein']*4+o['carbs']*4+o['fat']*9
    assert abs(est-o['kcal'])/max(o['kcal'],1) < 0.25, (o['id'], est, o['kcal'])
p=pathlib.Path(__file__).resolve().parent.parent/'data/src/main/assets/foods.json'
p.write_text(json.dumps({"version":1,"foods":out},ensure_ascii=False,indent=1))
print(len(out),"foods written")
