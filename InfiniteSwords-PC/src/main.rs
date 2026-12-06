use macroquad::prelude::*;
use macroquad::models::{draw_cube, draw_sphere};
use serde::{Deserialize, Serialize};
use std::{fs, path::PathBuf, time::Instant};

const W: usize = 5;
const N: usize = 25;
const BOSS_NAMES: [&str; 5] = ["IRON GOLEM", "ASHEN WYRM", "VOID TITAN", "ETERNAL DRAGON", "CELESTIAL DEVOURER"];
const RARITIES: [&str; 5] = ["COMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"];
const ITEMS: [&str; 6] = ["RING", "SHIELD", "AMULET", "HAT", "HELMET", "ARMOR"];

#[derive(Clone, Serialize, Deserialize)]
struct Artifact { id: u64, rarity: usize, kind: usize, value: f64 }
#[derive(Serialize, Deserialize)]
struct Save {
    board: [u32; N], coins: f64, shards: u64, reincarnation_points: u64,
    reincarnation_multiplier: f64, max_sword_tier: u32, mastery: Vec<u32>,
    income_level: u32, damage_level: u32, speed_level: u32, boss_wins: u32,
    boss_hp_left: f64, boss_hp_stage: u32, hero_level: u32, hero_xp: f64,
    hero_hp: f64, hero_vitality: u32, hero_power: u32, hero_armor: u32,
    hero_vampirism: u32, hero_crit_damage: u32, hero_crit_chance: u32,
    mana: f64, mana_capacity: u32, mana_regen: u32, skills: [u32;3],
    artifacts: Vec<Artifact>, equipped: Vec<u64>, selected: usize, seed: u64,
}
impl Default for Save {
    fn default() -> Self {
        let mut board=[0;N]; board[11]=1; board[13]=1;
        Self { board, coins:40.0, shards:0, reincarnation_points:0, reincarnation_multiplier:1.0,
            max_sword_tier:30, mastery:vec![0;1001], income_level:0, damage_level:0, speed_level:0,
            boss_wins:0,boss_hp_left:-1.0,boss_hp_stage:0,hero_level:1,hero_xp:0.0,hero_hp:100.0,
            hero_vitality:0,hero_power:0,hero_armor:0,hero_vampirism:0,hero_crit_damage:0,hero_crit_chance:0,
            mana:100.0,mana_capacity:0,mana_regen:0,skills:[0;3],artifacts:vec![],equipped:vec![],
            selected:usize::MAX,seed:104729 }
    }
}
struct Game { s: Save, tab: usize, notice: String, last_save: f64, boss_flash: f32, elapsed: f64, design: [f32;4] }
impl Game {
    fn new() -> Self { let mut g=Self{s:load(),tab:0,notice:String::new(),last_save:0.0,boss_flash:0.0,elapsed:0.0,design:[0.15,2.0,0.4,0.5]}; g.update_design(); g }
    fn save(&mut self) { if let Some(p)=save_path(){ if let Some(parent)=p.parent(){let _=fs::create_dir_all(parent);} if let Ok(v)=serde_json::to_string_pretty(&self.s){let _=fs::write(p,v);} } self.last_save=0.0; }
    fn max_mana(&self)->f64 {100.0+self.s.mana_capacity as f64*20.0}
    fn mana_regen(&self)->f64 {1.0+self.s.mana_regen as f64*0.25}
    fn hero_max_hp(&self)->f64 {100.0+self.s.hero_vitality as f64*20.0}
    fn highest(&self)->u32 {self.s.board.iter().copied().max().unwrap_or(0)}
    fn income(&self)->f64 {self.s.board.iter().map(|&t| if t==0 {0.0} else {0.12*2.25f64.powi((t-1).min(100) as i32)*(1.0+self.s.income_level as f64*0.15)*self.s.reincarnation_multiplier}).sum()}
    fn damage(&self)->f64 { let base=self.s.board.iter().map(|&t| if t==0 {0.0}else{2.0*1.7f64.powi((t-1).min(40) as i32)}).sum::<f64>(); base*(1.0+self.s.damage_level as f64*0.18+self.s.hero_power as f64*0.01)*self.s.reincarnation_multiplier }
    fn boss_stats(&self)->(f64,f64,f64) {let n=self.s.boss_wins as f64; ((120.0*2f64.powf(n)).min(1e12),(3.0+n*2.0+n*n*0.25).min(1e8),(100.0*1.9f64.powf(n)).min(1e12))}
    fn boss_hp(&self)->f64 {let (hp,_,_)=self.boss_stats(); if self.s.boss_hp_stage==self.s.boss_wins && self.s.boss_hp_left>=0.0 {self.s.boss_hp_left.min(hp)}else{hp}}
    fn cost(&self,t:u32)->f64 {35.0*2.45f64.powi(t.saturating_sub(1).min(30) as i32)}
    fn spawn(&mut self) { if let Some(i)=self.s.board.iter().position(|&x|x==0){let tier=self.highest().saturating_sub(5).max(1).min(self.s.max_sword_tier);self.s.board[i]=tier;self.s.seed=self.s.seed.wrapping_mul(6364136223846793005).wrapping_add(1);}}
    fn buy_sword(&mut self) {let tier=self.highest().saturating_sub(2).max(1).min(self.s.max_sword_tier);let cost=self.cost(tier);if self.s.coins<cost{self.notice="NOT ENOUGH GOLD".into();return} if let Some(i)=self.s.board.iter().position(|&x|x==0){self.s.coins-=cost;self.s.board[i]=tier;}else{self.notice="BOARD IS FULL".into();}}
    fn click_cell(&mut self,i:usize){if i>=N{return}let selected=self.s.selected;if selected==usize::MAX{if self.s.board[i]>0{self.s.selected=i;}return}if selected==i{self.s.selected=usize::MAX;return}
        let a=self.s.board[selected];let b=self.s.board[i];
        if a>0 && b==a {self.s.board[i]=a.saturating_add(1).min(self.s.max_sword_tier);self.s.board[selected]=0;self.s.selected=usize::MAX;self.s.coins+=self.cost(a)*0.12;self.notice="MERGE!".into();}
        else if b==0 {self.s.board[i]=a;self.s.board[selected]=0;self.s.selected=usize::MAX;}
        else if a>0 {self.s.board[selected]=b;self.s.board[i]=a;self.s.selected=usize::MAX;}
        else {self.s.selected=i;}
    }
    fn strike(&mut self,kind:u8){let cost=match kind{1=>25.0,2=>20.0,3=>30.0,_=>0.0};if self.s.mana<cost{self.notice="NOT ENOUGH MANA".into();return} self.s.mana-=cost;
        match kind {2=>{self.s.hero_hp=(self.s.hero_hp+10.0).min(self.hero_max_hp());self.notice="AEGIS ACTIVATED".into();},3=>{self.s.hero_hp=(self.s.hero_hp+self.hero_max_hp()*0.22).min(self.hero_max_hp());self.notice="VITAL SURGE".into();},_=>{let (_,armor,_)=self.boss_stats();let mut dmg=self.damage()*(if kind==1{3.0}else{1.0});if self.s.seed%100 < self.s.hero_crit_chance as u64 {dmg*=1.5+self.s.hero_crit_damage as f64*0.05;self.boss_flash=1.0;}let dealt=(dmg-armor*0.15).max(1.0);self.s.boss_hp_left=self.boss_hp()-dealt;self.s.boss_hp_stage=self.s.boss_wins;self.notice=format!("HIT  -{:0.0}",dealt);}}
    }
    fn boss_win(&mut self){let (_,_,reward)=self.boss_stats();self.s.coins+=reward*self.s.reincarnation_multiplier;self.s.boss_wins+=1;let xp=25.0*(1.45f64.powf(self.s.boss_wins as f64-1.0));self.s.hero_xp+=xp;while self.s.hero_xp>=100.0*self.s.hero_level as f64{self.s.hero_xp-=100.0*self.s.hero_level as f64;self.s.hero_level+=1;}
        self.s.boss_hp_left=-1.0;self.s.boss_hp_stage=self.s.boss_wins;self.s.hero_hp=self.hero_max_hp();self.s.shards+=2;
        self.s.seed=self.s.seed.wrapping_mul(6364136223846793005).wrapping_add(1);if self.s.seed%100<35{let rarity=if self.s.seed%1000>985{4}else if self.s.seed%100>85{3}else if self.s.seed%100>55{2}else if self.s.seed%100>25{1}else{0};let id=self.s.seed;self.s.artifacts.push(Artifact{id,rarity,kind:(id as usize)%ITEMS.len(),value:1.0+rarity as f64*0.5});}
        self.notice="BOSS DEFEATED · REWARDS CLAIMED".into();
    }
    fn upgrade(&mut self,which:usize){let (level,cost)=match which{0=>(self.s.income_level,150.0*1.12f64.powi(self.s.income_level as i32)),1=>(self.s.damage_level,180.0*1.12f64.powi(self.s.damage_level as i32)),2=>(self.s.speed_level,140.0*1.12f64.powi(self.s.speed_level as i32)),3=>(self.s.mana_capacity,120.0*1.65f64.powi(self.s.mana_capacity as i32)),_=>(self.s.mana_regen,120.0*1.65f64.powi(self.s.mana_regen as i32))};if self.s.coins<cost{self.notice="NOT ENOUGH GOLD".into();return}self.s.coins-=cost;match which{0=>self.s.income_level+=1,1=>self.s.damage_level+=1,2=>self.s.speed_level+=1,3=>self.s.mana_capacity+=1,_=>self.s.mana_regen+=1};let _=level;}
    fn hero_upgrade(&mut self,which:usize){let levels=[self.s.hero_vitality,self.s.hero_power,self.s.hero_armor,self.s.hero_vampirism,self.s.hero_crit_damage,self.s.hero_crit_chance];let cost=195.0*1.16f64.powi(levels[which] as i32);if self.s.coins<cost{self.notice="NOT ENOUGH GOLD".into();return}self.s.coins-=cost;match which{0=>self.s.hero_vitality+=1,1=>self.s.hero_power+=1,2=>self.s.hero_armor+=1,3=>self.s.hero_vampirism=self.s.hero_vampirism.saturating_add(1).min(50),4=>self.s.hero_crit_damage+=1,_=>self.s.hero_crit_chance=self.s.hero_crit_chance.saturating_add(1).min(50)}}
    fn skill(&mut self,i:usize){let cost=10.0+self.s.skills[i] as f64*5.0;if self.s.reincarnation_points as f64 < cost{self.notice="NEED REINCARNATION POINTS".into();return}self.s.reincarnation_points-=cost as u64;self.s.skills[i]+=1;}
    fn reincarnate(&mut self){let reward=self.s.boss_wins as u64*2+self.highest().saturating_sub(5) as u64;if reward==0{self.notice="REACH A HIGHER TIER OR DEFEAT BOSSES FIRST".into();return}self.s.reincarnation_points+=reward;self.s.reincarnation_multiplier+=reward as f64*0.05;self.s.max_sword_tier=self.s.max_sword_tier.saturating_add(1).min(1000);self.s.board=[0;N];self.s.board[11]=1;self.s.board[13]=1;self.s.coins=40.0;self.s.shards=0;self.s.income_level=0;self.s.damage_level=0;self.s.speed_level=0;self.s.boss_wins=0;self.s.boss_hp_left=-1.0;self.s.mana=100.0;self.s.mana_capacity=0;self.s.mana_regen=0;self.s.hero_vitality=0;self.s.hero_power=0;self.s.hero_armor=0;self.s.hero_vampirism=0;self.s.hero_crit_damage=0;self.s.hero_crit_chance=0;self.s.selected=usize::MAX;self.notice=format!("REINCARNATION +{} RP",reward);}
    fn update_design(&mut self){let tier=self.highest().max(1) as f32;let stage=tier;let seed=(self.s.seed%1_000_000) as f32/1_000_000.0;let input=[stage/30.0,seed,(seed*std::f32::consts::TAU).sin(),(seed*std::f32::consts::TAU).cos()];let model:serde_json::Value=serde_json::from_str(include_str!("../assets/sword_design_model.json")).unwrap_or_default();let w1=&model["w1"];let b1=&model["b1"];let w2=&model["w2"];let b2=&model["b2"];let mut h=[0.0f32;10];for j in 0..10{let mut z=b1[j].as_f64().unwrap_or(0.0) as f32;for i in 0..4{z+=input[i]*w1[i][j].as_f64().unwrap_or(0.0) as f32;}h[j]=z.tanh();}let mut out=[0.0f32;12];for j in 0..12{let mut z=b2[j].as_f64().unwrap_or(0.0) as f32;for i in 0..10{z+=h[i]*w2[i][j].as_f64().unwrap_or(0.0) as f32;}out[j]=1.0/(1.0+(-z).exp());}let stage=tier as u32+self.s.mastery.get(tier as usize).copied().unwrap_or(0)/3;self.design=[(0.10+out[0]*0.2).clamp(0.09,0.52), (1.45+out[1]*2.1).clamp(1.35,3.65),out[2], if stage<=3{0.0}else{out[11]}];}
}

fn save_path()->Option<PathBuf>{directories::ProjectDirs::from("com","CNW","InfiniteSwords3D").map(|p|p.data_dir().join("save.json"))}
fn load()->Save{save_path().and_then(|p|fs::read_to_string(p).ok()).and_then(|s|serde_json::from_str(&s).ok()).unwrap_or_default()}
fn money(v:f64)->String{if v>=1e12{format!("{:0.2}T",v/1e12)}else if v>=1e9{format!("{:0.2}B",v/1e9)}else if v>=1e6{format!("{:0.2}M",v/1e6)}else if v>=1e3{format!("{:0.1}K",v/1e3)}else{format!("{:0.0}",v)}}
fn panel(x:f32,y:f32,w:f32,h:f32,c:Color){draw_rectangle(x,y,w,h,Color::new(c.r,c.g,c.b,0.95));draw_rectangle_lines(x,y,w,h,1.0,Color::new(0.25,0.36,0.56,1.0));}
fn button(label:&str,x:f32,y:f32,w:f32,h:f32,enabled:bool)->bool{let (mx,my)=mouse_position();let hot=mx>=x&&mx<=x+w&&my>=y&&my<=y+h;let c=if !enabled{Color::new(0.15,0.18,0.24,1.)}else if hot{Color::new(0.20,0.42,0.68,1.)}else{Color::new(0.12,0.25,0.43,1.)};panel(x,y,w,h,c);let fs=if w<100.0{14.0}else{17.0};let tw=measure_text(label,None,fs as u16,1.0).width;draw_text(label,x+(w-tw)/2.0,y+h*0.63,fs,if enabled{WHITE}else{GRAY});hot&&is_mouse_button_pressed(MouseButton::Left)&&enabled}
fn label(t:&str,x:f32,y:f32,size:f32,c:Color){draw_text(t,x,y,size,c);}
fn boss_model(stage:usize,time:f32,flash:f32){let bob=(time*2.0).sin()*0.08;let body=match stage{0=>Color::new(0.43,0.51,0.63,1.),1=>Color::new(0.17,0.56,0.52,1.),2=>Color::new(0.36,0.25,0.62,1.),3=>Color::new(0.67,0.28,0.19,1.),_=>Color::new(0.30,0.44,0.69,1.)};let glow=match stage{0=>GOLD,1=>SKYBLUE,2=>PURPLE,3=>ORANGE,_=>Color::new(0.45,0.86,1.,1.)};let body=if flash>0.0{WHITE}else{body};let y=bob;
    match stage{0=>{draw_cube(vec3(0.,y,0.),vec3(1.35,1.25,0.8),None,body);draw_sphere(vec3(0.,0.9+y,0.),0.43,None,GRAY);draw_cube(vec3(-0.92,y+0.25,0.),vec3(0.45,0.65,0.55),None,GRAY);draw_cube(vec3(0.92,y+0.25,0.),vec3(0.45,0.65,0.55),None,GRAY);draw_cube(vec3(-0.42,y-0.75,0.),vec3(0.35,0.8,0.4),None,DARKGRAY);draw_cube(vec3(0.42,y-0.75,0.),vec3(0.35,0.8,0.4),None,DARKGRAY);},
    1=>{for i in 0..6{let a=i as f32*0.55+time*0.3;draw_sphere(vec3(a.sin()*0.35,y-0.9+i as f32*0.32,a.cos()*0.12),0.34-i as f32*0.018,None,body);}draw_sphere(vec3(0.3,y+0.95,0.),0.43,None,body);draw_cube(vec3(-0.8,y+0.35,0.),vec3(0.95,0.12,0.65),None,glow);draw_cube(vec3(0.8,y+0.35,0.),vec3(0.95,0.12,0.65),None,glow);},
    2=>{draw_sphere(vec3(0.,y,0.),0.95,None,body);draw_sphere(vec3(0.,y,0.65),0.28,None,glow);for i in 0..6{let a=i as f32*std::f32::consts::TAU/6.0+time*0.4;draw_sphere(vec3(a.cos()*1.1,y+a.sin()*0.8,0.),0.18,None,glow);}},
    3=>{draw_sphere(vec3(0.,y-0.1,0.),0.68,None,body);draw_sphere(vec3(0.,y+0.65,0.12),0.4,None,body);draw_sphere(vec3(0.,y+0.9,0.4),0.25,None,GRAY);draw_cube(vec3(-0.95,y+0.35,0.),vec3(1.0,0.12,0.7),None,glow);draw_cube(vec3(0.95,y+0.35,0.),vec3(1.0,0.12,0.7),None,glow);draw_cube(vec3(0.,y-1.0,-0.55),vec3(0.22,0.22,1.3),None,body);},
    _=>{draw_sphere(vec3(0.,y,0.),0.82,None,body);for i in -1..=1{draw_sphere(vec3(i as f32*0.48,y+0.55,0.52),0.22,None,GRAY);draw_sphere(vec3(i as f32*0.48,y+0.55,0.72),0.09,None,glow);}for i in 0..5{let a=i as f32*std::f32::consts::TAU/5.0+time*0.5;draw_cube(vec3(a.cos()*1.0,y+a.sin()*0.7,0.),vec3(0.12,0.65,0.12),None,glow);}}
    }
}
fn sword_model(time:f32,design:[f32;4]){let sway=(time*0.8).sin()*0.12;draw_cube(vec3(0.,-0.35,0.),vec3(0.16,0.65,0.18),None,Color::new(0.28,0.18,0.12,1.));draw_cube(vec3(0.,0.05,0.),vec3(0.62,0.10,0.18),None,GRAY);draw_cube(vec3(0.,0.95+sway,0.),vec3(design[0]*2.0,design[1],0.10),None,Color::new(0.68,0.75,0.84,1.));draw_sphere(vec3(0.,1.95+sway,0.),0.10,None,GOLD);}

#[macroquad::main("INFINITE SWORDS 3D")]
async fn main(){let mut g=Game::new();let mut last=get_time();loop{let dt=(get_time()-last).min(0.25);last=get_time();g.elapsed+=dt;g.boss_flash=(g.boss_flash-dt as f32*1.8).max(0.0);g.s.coins+=g.income()*dt;g.s.mana=(g.s.mana+g.mana_regen()*dt).min(g.max_mana());g.s.hero_hp=(g.s.hero_hp+dt*0.15).min(g.hero_max_hp());let spawn_interval=(30.0*(0.88f64.powi(g.s.speed_level as i32))).max(9.0);if g.elapsed>=spawn_interval{g.elapsed=0.0;if g.s.board.iter().any(|&v|v==0){g.spawn();}}
    clear_background(Color::new(0.025,0.035,0.085,1.));let sw=screen_width();let sh=screen_height();label("INFINITE SWORDS 3D",24.,34.,27.,WHITE);label(&format!("GOLD  {}     +{}/s",money(g.s.coins),money(g.income())),24.,63.,18.,GOLD);label(&format!("HERO LVL {}   XP {:0.0}   MANA {:0.0}/{:0.0}",g.s.hero_level,g.s.hero_xp,g.s.mana,g.max_mana()),sw*0.52,63.,15.,SKYBLUE);
    let tabs=["FORGE","SHOP","BLADES","HERO","BOSS"];let tw=(sw-40.)/5.;for i in 0..5{let x=20.+i as f32*tw;if button(tabs[i],x,78.,tw-5.,34.,true){g.tab=i;}}
    let top=124.;let bottom=sh-48.;
    match g.tab{
    0=>{label("FORGE BOARD  ·  5 × 5",24.,top+20.,19.,WHITE);let size=((sw*0.55).min((bottom-top-40.)*0.19)).max(46.);let ox=24.;let oy=top+35.;for i in 0..N{let x=ox+(i%W) as f32*(size+5.);let y=oy+(i/W) as f32*(size+5.);let tier=g.s.board[i];let chosen=g.s.selected==i;panel(x,y,size,size,if chosen{Color::new(0.35,0.43,0.75,1.)}else if tier==0{Color::new(0.08,0.12,0.22,1.)}else{Color::new(0.12,0.20,0.34,1.)});if tier>0{let c=if tier<4{Color::new(0.65,0.68,0.72,1.)}else if tier<8{SKYBLUE}else if tier<15{VIOLET}else{GOLD};draw_text(&format!("⚔"),x+size*0.28,y+size*0.47,size*0.42,c);draw_text(&format!("T{}",tier),x+6.,y+size-7.,14.,WHITE);}if is_mouse_button_pressed(MouseButton::Left){let (mx,my)=mouse_position();if mx>=x&&mx<=x+size&&my>=y&&my<=y+size{g.click_cell(i);}}}let px=sw*0.62;panel(px,top+15.,sw-px-20.,bottom-top-25.,Color::new(0.07,0.11,0.21,1.));label("SWORD PREVIEW",px+18.,top+43.,18.,WHITE);set_camera(&Camera3D{position:vec3(px+120.,1.4,6.0),target:vec3(px+120.,0.3,0.),up:vec3(0.,1.,0.),..Default::default()});sword_model(get_time() as f32,g.design);set_default_camera();label(&format!("TIER {}",g.highest()),px+20.,top+bottom*0.0+225.,16.,SKYBLUE);if button("SUMMON SWORD",px+15.,bottom-95.,sw-px-50.,38.,true){g.buy_sword();}if button("REMOVE SELECTED",px+15.,bottom-48.,sw-px-50.,34.,g.s.selected<N){if g.s.selected<N{g.s.board[g.s.selected]=0;g.s.selected=usize::MAX;}}label(&g.notice,24.,bottom-8.,14.,YELLOW);},
    1=>{label("UPGRADES · GOLD",24.,top+24.,21.,WHITE);let rows=[("INCOME","Increase passive gold income"),("DAMAGE","Increase hero attack damage"),("SPAWN SPEED","Spawn swords faster"),("MANA CAPACITY","+20 maximum mana"),("MANA REGEN","+0.25 mana per second")];for i in 0..5{let y=top+48.+i as f32*76.;panel(24.,y,sw-48.,66.,Color::new(0.07,0.11,0.21,1.));label(rows[i]0.0,40.,y+25.,18.,WHITE);label(rows[i]0.1,40.,y+48.,13.,LIGHTGRAY);let lvl=match i{0=>g.s.income_level,1=>g.s.damage_level,2=>g.s.speed_level,3=>g.s.mana_capacity,_=>g.s.mana_regen};let cost=if i<3{[150.,180.,140.][i]*1.12f64.powi(lvl as i32)}else{120.0*1.65f64.powi(lvl as i32)};if button(&format!("BUY · {}",money(cost)),sw-190.,y+14.,150.,38.,g.s.coins>=cost){g.upgrade(i);}}label(&g.notice,24.,bottom-8.,14.,YELLOW);},
    2=>{label("WEAPON WORKSHOP",24.,top+24.,21.,WHITE);let tier=g.highest().max(1) as usize;label(&format!("CURRENT TIER  {}     MASTERY RANK  {}",tier,g.s.mastery.get(tier).copied().unwrap_or(0)),24.,top+54.,16.,SKYBLUE);set_camera(&Camera3D{position:vec3(sw*0.5,1.0,6.0),target:vec3(sw*0.5,0.3,0.),up:vec3(0.,1.,0.),..Default::default()});sword_model(get_time() as f32,g.design);set_default_camera();if button("GENERATE NEW DESIGN",24.,bottom-110.,sw-48.,38.,true){g.s.seed=g.s.seed.wrapping_add(7919);g.update_design();}let rank=g.s.mastery.get(tier).copied().unwrap_or(0);if button(&format!("UPGRADE MASTERY · {} RP",rank+1),24.,bottom-60.,sw-48.,38.,g.s.reincarnation_points>=rank as u64+1){g.s.reincarnation_points-=rank as u64+1;if tier<g.s.mastery.len(){g.s.mastery[tier]+=1;}g.update_design();}label("LOCAL 4-10-12 NEURAL DESIGN · OFFLINE",24.,top+90.,13.,GREEN);},
    3=>{label("HERO · LEVEL & EQUIPMENT",24.,top+24.,21.,WHITE);label(&format!("LEVEL {}   XP {:0.0}/{}",g.s.hero_level,g.s.hero_xp,100*g.s.hero_level),24.,top+55.,17.,SKYBLUE);label(&format!("HP {:0.0}/{:0.0}     MANA {:0.0}/{:0.0}",g.s.hero_hp,g.hero_max_hp(),g.s.mana,g.max_mana()),24.,top+82.,16.,GREEN);let names=["VITALITY","POWER (+1% SWORD DAMAGE)","ARMOR","VAMPIRISM","CRIT DAMAGE","CRIT CHANCE"];for i in 0..6{let y=top+106.+i as f32*47.;let lvl=[g.s.hero_vitality,g.s.hero_power,g.s.hero_armor,g.s.hero_vampirism,g.s.hero_crit_damage,g.s.hero_crit_chance][i];label(&format!("{}  ·  LV {}",names[i],lvl),28.,y+23.,15.,WHITE);if button("UPGRADE",sw-145.,y,115.,31.,true){g.hero_upgrade(i);}}let sy=bottom-104.;for i in 0..3{if button(&["PERMANENT STRIKE","PERMANENT SHIELD","PERMANENT HEAL"][i],24.+i as f32*(sw-48.)/3.,sy,(sw-58.)/3.,32.,true){g.skill(i);}}label(&format!("REINCARNATION POINTS: {}",g.s.reincarnation_points),24.,bottom-55.,15.,GOLD);if button("REINCARNATE",24.,bottom-43.,sw-48.,34.,true){g.reincarnate();}label(&g.notice,24.,bottom-8.,13.,YELLOW);},
    _=>{let stage=(g.s.boss_wins as usize)%5;let (maxhp,armor,reward)=g.boss_stats();let hp=g.boss_hp();label(&format!("BOSS {}  ·  {}",g.s.boss_wins+1,BOSS_NAMES[stage]),24.,top+22.,20.,WHITE);label(&format!("HP {} / {}     ARMOR {:0.0}",money(hp),money(maxhp),armor),24.,top+52.,15.,Color::new(1.,0.55,0.45,1.));panel(24.,top+65.,sw-48.,14.,Color::new(0.25,0.12,0.15,1.));panel(24.,top+65.,(sw-48.)*(hp/maxhp).clamp(0.,1.) as f32,14.,Color::new(0.9,0.2,0.26,1.));set_camera(&Camera3D{position:vec3(0.,1.3,7.0),target:vec3(0.,0.,0.),up:vec3(0.,1.,0.),..Default::default()});boss_model(stage,get_time() as f32,g.boss_flash);set_default_camera();let y=bottom-115.;if button("QUICK STRIKE",24.,y,sw*0.29,38.,true){g.strike(0);}if button("ARCANE STRIKE · 25 MP",sw*0.33,y,sw*0.32,38.,g.s.mana>=25.){g.strike(1);}if button("AEGIS · 20 MP",24.,y+48.,sw*0.29,34.,g.s.mana>=20.){g.strike(2);}if button("VITAL SURGE · 30 MP",sw*0.33,y+48.,sw*0.32,34.,g.s.mana>=30.){g.strike(3);}if button("BOSS ATTACK",sw*0.69,y,sw*0.27,82.,true){g.strike(0);if g.boss_hp()<=0.0{g.boss_win();}}if g.boss_hp()<=0.0{g.boss_win();}label(&format!("REWARD  {} GOLD    ·    HERO XP GROWS WITH EACH BOSS",money(reward)),24.,bottom-8.,13.,GOLD);label(&g.notice,24.,top+94.,13.,YELLOW);}
    }
    panel(0.,sh-36.,sw,36.,Color::new(0.035,0.05,0.10,1.));label("CNW STUDIOS  ·  PC EDITION  ·  RUST",20.,sh-12.,12.,Color::new(0.45,0.57,0.72,1.));if is_key_pressed(KeyCode::Escape){g.save();break;}if g.last_save>5.0{g.save();}else{g.last_save+=dt;}if is_key_pressed(KeyCode::F5){g.save();g.notice="GAME SAVED".into();}
    next_frame().await;
}}
