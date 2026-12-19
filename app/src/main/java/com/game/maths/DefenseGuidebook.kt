package com.game.maths

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun DefenseGuidebook(
    onBack: () -> Unit, battlefield: DefenseBattlefield = DefenseBattlefield.LAWN_POOL,
    initialZombie: ZombieKind? = null, initialPlant: DefensePlant? = null,
    inspected: DefenseZombieUnit? = null, gardenExtraChallenge: Boolean = false
) {
    var tab by remember { mutableIntStateOf(if (initialZombie != null) 1 else 0) }
    var plant by remember { mutableStateOf(initialPlant ?: DefensePlant.PEA) }
    var zombie by remember { mutableStateOf(initialZombie ?: ZombieKind.DRIFTER) }
    val active = inspected?.takeIf { it.type == zombie }
    val graft = active?.bud
    Column(Modifier.fillMaxSize().background(Color(0xFF17223F)).gameSafeArea().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onBack).padding(horizontal = 12.dp, vertical = 6.dp))
            Column(Modifier.weight(1f)) {
                Text("单位图鉴", color = Color(0xFFFFC65A), fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("看图识别 · 了解用途、限制与应对方式", color = Color.White, fontSize = 11.sp)
            }
            GuideTab("植物", tab == 0) { tab = 0 }
            Spacer(Modifier.width(6.dp))
            GuideTab("来袭单位", tab == 1) { tab = 1 }
            Spacer(Modifier.width(6.dp))
            GuideTab("地形规则", tab == 2) { tab = 2 }
            Spacer(Modifier.width(8.dp))
            GardenButton("返回", onClick = onBack)
        }
        Row(Modifier.fillMaxSize().weight(1f), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            LazyColumn(Modifier.weight(.43f).fillMaxHeight().clip(RoundedCornerShape(15.dp))
                .background(Color(0xFF263654)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (tab == 0) items(DefensePlant.entries) { entry ->
                    GuideListPlant(entry, plant == entry) { plant = entry }
                } else if (tab == 1) items(ZombieKind.entries) { entry ->
                    GuideListZombie(entry, zombie == entry, inspected?.takeIf { it.type == entry }) { zombie = entry }
                }
            }
            val detailScroll = key(tab, plant, zombie) { rememberScrollState() }
            Column(Modifier.weight(.57f).fillMaxHeight().clip(RoundedCornerShape(15.dp))
                .background(Color(0xFFF4F0DF)).padding(13.dp).verticalScroll(detailScroll),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (tab == 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        PlantPortrait(plant, Modifier.size(112.dp, 84.dp), animate = true)
                        Column {
                            Text(plant.title, color = Color(0xFF253453), fontSize = 23.sp, fontWeight = FontWeight.Black)
                            Text(plant.roleLabel(), color = Color(0xFF4D6681), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(if (plant == DefensePlant.IMITATER) "阳光和冷却时间与目标卡相同，变身约需 0.8 秒。"
                        else "花费 ${plant.cost} 阳光  ·  冷却 ${plant.rechargeMs / 1_000f} 秒  ·  耐久 ${plant.health}",
                        color = Color(0xFF253453), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (plant.intervalMs > 0) Text("${if (plant.kind == PlantKind.GENERATOR || plant.kind == PlantKind.TWIN_GENERATOR) "生产周期" else "攻击间隔"}：${plant.intervalMs / 1_000f} 秒",
                        color = Color(0xFF253453), fontSize = 11.sp)
                    if (plant == DefensePlant.IMITATER) {
                        GuideSection("战斗中怎么用", plant.useText())
                        GuideSection("可以连续种两株吗？", plant.guideText())
                        GuideSection("换目标或取消", "落地前点另一张普通植物卡就能换目标，再点模仿者可取消。不能复制升级植物或模仿者自己。")
                    } else {
                        GuideSection("它会做什么", plant.guideText())
                        GuideSection("怎么使用", plant.useText())
                        GuideSection("克制与限制", plant.counterText())
                    }
                } else if (tab == 1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        GuideEnemy(zombie, active, Modifier.size(112.dp, 84.dp), animate = true)
                        Column {
                            Text(graft?.graftName() ?: zombie.title, color = Color(0xFF253453), fontSize = 23.sp, fontWeight = FontWeight.Black)
                            Text(if (graft != null) "植物僵尸 · ${zombie.title}" else zombie.roleLabel(), color = Color(0xFF4D6681), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("${if (active == null) "生命" else "当前生命"} ${active?.health ?: zombie.health}  ·  护甲 ${active?.armor ?: zombie.armor}  ·  基础速度 ${active?.baseMoveSpeed ?: zombie.speed} 格/秒  ·  啃食间隔 ${zombie.biteMs / 1_000f}s",
                        color = Color(0xFF253453), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    GuideSection("它会做什么", when (graft) {
                        DefensePlant.PEA -> "每 1.5 秒向左直射一颗豌豆，每颗造成 20 点伤害。"
                        DefensePlant.DOUBLE -> "每 1.5 秒连射两颗豌豆，两发相隔 0.18 秒，每颗造成 20 点伤害。"
                        DefensePlant.WALL -> "坚果壳额外提供 280 点护甲。外壳受损时会裂开，它只会近身啃咬。"
                        DefensePlant.JALAPENO -> "进入中场后头部发亮，蓄力 1.1 秒后烧掉这一行的植物，保留荷叶。"
                        else -> zombie.guideText()
                    })
                    GuideSection("如何应对", when (graft) {
                        DefensePlant.PEA, DefensePlant.DOUBLE -> "在前排种坚果挡弹。它开始啃咬后就会停火，后排射手可以继续攻击。"
                        DefensePlant.JALAPENO -> "优先集火或用窝瓜提前拦截。寒冰射手能延缓它的蓄力。"
                        DefensePlant.WALL -> "用双发射手持续破甲，或用窝瓜近身拦截。"
                        else -> zombie.counterText()
                    })
                } else {
                    Text("这关的轨道", color = Color(0xFF253453), fontSize = 21.sp, fontWeight = FontWeight.Black)
                    GuideSection("当前战场：${battlefield.title}", battlefield.detail)
                    GuideSection("陆地与泳池", if (battlefield.hasPool)
                        "第 3、4 行是水路，两侧各有两行陆地。普通植物先放荷叶，香蒲由荷叶升级。海蘑菇和缠绕海草直接种在空水格。"
                        else "当前没有水域，荷叶、海蘑菇、缠绕海草和香蒲无法部署。")
                    if (battlefield.night) GuideSection("夜间与墓碑", "冒险第四章雾夜泳池开场即有右侧迷雾，随关卡推进扩大范围；灯笼草照亮周围 5×7 格，三叶草可暂时吹散全场迷雾。")
                    if (battlefield.roof) GuideSection("屋顶与花盆", "开局左侧已有花盆。空瓦先放花盆，再种盆上的植物。僵尸在上层植物被吃掉后会继续啃咬花盆。")
                    GuideSection("清扫器", when {
                        battlefield.roof -> "每条开放路线配有屋顶清扫器，触发后沿斜坡驶上平顶。"
                        battlefield.hasPool -> "陆地有草地小推车，水路有泳池清扫器。"
                        else -> "每条开放路线配有草地小推车。"
                    } + "每台只能用一次，僵尸抵达防线时会沿该行清场。")
                    GuideSection("阳光收集", "普通阳光答对 +$STAR_REWARD，阳光菇前 120 秒每份 +$SMALL_SUN_REWARD。每份普通阳光有 20% 概率变成大阳光，连续 4 份普通后第 5 份一定出现。大阳光只能手动答题领取，答对 +75。答错或放弃会失去这一份，噩梦中答错还会扣 25 阳光。")
                    GuideSection("大阳光出题", if (gardenExtraChallenge)
                        "已开启进阶。每题只扩大数字范围或多算一步，运算和答题方式不变。无法加难时，可在设置中降低上限、减少数字个数或关闭进阶。"
                    else "当前跟随练习设置。大小阳光都按你选的数字范围、运算、数字个数和答题方式出题。在设置中可以单独给大阳光开启进阶。")
                    GuideSection("种植顺序", "左侧选植物，再点高亮格。绿点标出可种的空地，绿框标出可以使用的底座、植物或墓碑。选择铲除后点击已有植物可移除。")
                    GuideSection("主线特别挑战", "每章第 5 和第 10 关有特别玩法。传送带会自动送卡，砸罐子能收集卡片。可以提前答题解锁多张，选中后点棋盘使用。简单答题暂停，困难继续战斗，噩梦继续战斗且答错销毁当前卡。稍后再答会保留原题。")
                    GuideSection("我是僵尸", "左侧僵尸卡的位置固定。点卡答题，答对后直接点右侧蓝格派出。再点选中的卡可取消。派出才扣阳光，吃掉一株向日葵自动获得 125 阳光。")
                    GuideSection("锤僵尸与砸罐子", "2-5 每张星锤能敲 $HAMMER_USES 次，点空不扣次数。4-5 要用植物击倒至少 $VASE_DEFEATS 个敌人。清扫器和雪人撤退不计入，砸完罐子后击倒数不足会提示下一只敌人出现的行。")
                    GuideSection("植物僵尸", "豌豆朝左直飞，每 1.5 秒一轮，双发分两次射出。坚果可以挡弹，贴近植物后射手会停火啃咬。辣椒僵尸在中场发亮后烧掉一行，尽早击倒它。")
                    GuideSection(DefenseRule.FINALE.title, "冒险 5-10 和迷你第 20 关的机甲抬头时免伤，低头露出核心时空闲投手会集火。每损失四分之一生命，机甲的外观都会变化。蓄力和滚动期间，寒冰菇在任意行挡火球，火爆辣椒在冰球所在行使用。两张卡都不需要花盆，反制成功多争取 3 秒。")
                    GuideSection("常规关难度与暂停", "简单：32 秒首敌、基础间隔 30 秒；困难：26 秒、25 秒；噩梦：20 秒、21 秒。波次会逐步加快。简单答题暂停，困难/噩梦答题不停战；噩梦答错扣 25 阳光。")
                    GuideSection("经典单位交互", "磁力菇可吸走金属护具与工具；叶子保护伞覆盖周围 3×3 格，能挡蹦极抓取和篮球。屋顶战场会出现投篮、蹦极与僵王博士；夜间墓园会出现夜间专属单位。")
                }
            }
        }
    }
}

@Composable
private fun GuideTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(label, color = if (selected) Color(0xFF253453) else Color.White,
        fontWeight = FontWeight.Bold, fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFFFFC65A) else Color(0xFF34486B))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 10.dp))
}

@Composable
private fun GuideListPlant(entry: DefensePlant, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp))
        .background(if (selected) Color(0xFFFFC65A) else Color(0xFF34486B))
        .clickable(onClick = onClick).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        PlantPortrait(entry, Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.title, color = if (selected) Color(0xFF253453) else Color.White,
                fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (entry == DefensePlant.IMITATER) "按目标卡消耗阳光" else "${entry.cost} 阳光 · ${entry.roleLabel()}",
                color = if (selected) Color(0xFF253453) else Color(0xFFD2DFEF), fontSize = 9.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GuideEnemy(type: ZombieKind, unit: DefenseZombieUnit?, modifier: Modifier, animate: Boolean = false) {
    if (unit?.graft != null) Canvas(modifier) {
        drawGraftZombie(unit, center, size.minDimension * .33f, frame = 0, swimming = type == ZombieKind.DUCK)
    } else ZombiePortrait(type, modifier, animate)
}

@Composable
private fun GuideListZombie(entry: ZombieKind, selected: Boolean, unit: DefenseZombieUnit?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp))
        .background(if (selected) Color(0xFFFFC65A) else Color(0xFF34486B))
        .clickable(onClick = onClick).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        GuideEnemy(entry, unit, Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(unit?.bud?.graftName() ?: entry.title, color = if (selected) Color(0xFF253453) else Color.White,
                fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("生命 ${unit?.health ?: entry.health} · 护甲 ${unit?.armor ?: entry.armor}",
                color = if (selected) Color(0xFF253453) else Color(0xFFD2DFEF), fontSize = 9.sp)
        }
    }
}

@Composable
private fun GuideSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = Color(0xFF3D745F), fontSize = 12.sp, fontWeight = FontWeight.Black)
        Text(body, color = Color(0xFF253453), fontSize = 13.sp, lineHeight = 18.sp)
    }
}

private fun DefensePlant.roleLabel() = if (this == DefensePlant.IMITATER) "复制普通植物" else when (kind) {
    PlantKind.GENERATOR, PlantKind.TWIN_GENERATOR -> "资源生产"
    PlantKind.SHOT, PlantKind.SLOW_SHOT, PlantKind.DOUBLE_SHOT, PlantKind.TRIPLE_SHOT,
    PlantKind.GATLING, PlantKind.CACTUS, PlantKind.SPLIT_SHOT, PlantKind.STAR_SHOT, PlantKind.CATTAIL -> "远程攻击"
    PlantKind.WALL, PlantKind.PUMPKIN -> "防护"
    PlantKind.BLAST, PlantKind.MINE, PlantKind.ROW_BLAST -> "爆发攻击"
    PlantKind.EAT, PlantKind.KELP -> "近身一次性攻击"
    PlantKind.FREEZE, PlantKind.PIERCE, PlantKind.LOB, PlantKind.LOB_SLOW, PlantKind.GLOOM, PlantKind.COB -> "特殊攻击"
    PlantKind.SPIKE -> "地面持续伤害"
    PlantKind.SUPPORT, PlantKind.AQUATIC, PlantKind.TORCH, PlantKind.MAGNET, PlantKind.COFFEE,
    PlantKind.GARLIC, PlantKind.UMBRELLA, PlantKind.UPGRADE -> "辅助/地形"
}

private fun DefensePlant.guideText() = when (this) {
    DefensePlant.SUN -> "向日葵周期产出阳光；本模式以答题晶体代替阳光，答对后领取。"
    DefensePlant.PEA -> "豌豆射手向同一行发射豌豆，造成持续伤害。"
    DefensePlant.CHERRY -> "樱桃炸弹短暂引爆，对周围 3×3 范围造成大量伤害后消失。"
    DefensePlant.WALL -> "坚果墙耐久很高，能挡住同一行的僵尸，为后排争取时间。"
    DefensePlant.MINE -> "埋下后需 ${MINE_ARMING_MS / 1_000} 秒准备。就绪后可炸到同格的地下矿工，撑杆和跳跳僵尸能跳过去。"
    DefensePlant.SNOW -> "寒冰射手发射冰豌豆，命中后降低僵尸移动速度。"
    DefensePlant.CHOMPER -> "能吞掉前方一只普通地面僵尸，吞下后需要时间消化。遇到巨人会连续撕咬。"
    DefensePlant.DOUBLE -> "双发射手每次连续发射两颗豌豆。"
    DefensePlant.PUFF -> "小喷菇免费，孢子射程约 3 格；白天沉睡，需用咖啡豆唤醒。"
    DefensePlant.SUNSHROOM -> "白天需要咖啡豆唤醒。小阳光菇的普通阳光每份 +$SMALL_SUN_REWARD，累计清醒 120 秒后长大，每份 +$STAR_REWARD。两个阶段都有机会产出大阳光。"
    DefensePlant.FUME -> "大喷菇白天沉睡；唤醒后向前喷射约 4 格烟雾，穿透并命中沿途僵尸，也能绕过铁门。"
    DefensePlant.GRAVE -> "夜间墓园中会出现墓碑。选墓碑吞噬者后点击墓碑，它会咬碎墓碑并消失。"
    DefensePlant.HYPNO -> "魅惑菇白天需要咖啡豆唤醒。吃下清醒魅惑菇的普通僵尸会转为友军。"
    DefensePlant.SCAREDY -> "胆小菇是低花费长程射手；白天沉睡，唤醒后若周围 3×3 格出现僵尸会躲藏并停火。"
    DefensePlant.ICE -> "寒冰菇白天沉睡。唤醒后让敌人减速 5 秒，前 4 秒冻结地面敌人。飞行中的气球只减速。"
    DefensePlant.DOOM -> "白天要用咖啡豆唤醒。爆炸半径约 3.5 格，只有种下的那一格会留下弹坑，${DOOM_CRATER_MS / 60_000} 分钟后可再种。同格的荷叶、花盆和南瓜头会被炸掉。"
    DefensePlant.LILYPAD -> "荷叶铺在水面后，可在同一格种植普通植物。上方植物被吃掉后，僵尸会继续啃咬荷叶。"
    DefensePlant.SQUASH -> "窝瓜压扁前方近距离的僵尸，攻击后消失。"
    DefensePlant.THREEPEATER -> "三线射手同时向本行及上下相邻行发射豌豆。"
    DefensePlant.TANGLE -> "缠绕海草只能种在水中；僵尸进入同格时将其拉下水。"
    DefensePlant.JALAPENO -> "火爆辣椒清除整行僵尸后消失。"
    DefensePlant.SPIKEWEED -> "地刺持续扎伤踩过本格的僵尸；撞上普通冰车时会与其同归于尽。"
    DefensePlant.TORCHWOOD -> "普通豌豆经过树桩会变成火球。冰豌豆穿过第一棵时解冻，再穿过一棵才会点燃。"
    DefensePlant.TALLNUT -> "高坚果耐久高于坚果墙，能挡路且不会被撑杆跳过。"
    DefensePlant.SEASHROOM -> "海蘑菇免费、只能种在水中，孢子射程约 3 格；白天沉睡，需用咖啡豆唤醒。"
    DefensePlant.PLANTERN -> "冒险第四章开局即有迷雾：4-1 遮挡右侧三列，4-2 至 4-4 和 4-6 遮挡四列，4-7 至 4-9 遮挡五列；灯笼草照亮周围 5×7 格，让其中单位重新可见。"
    DefensePlant.CACTUS -> "同一行前方出现气球时，仙人掌会伸长身体，越过地面敌人射刺。气球破了就缩回，继续攻击地面。"
    DefensePlant.BLOVER -> "吹走场上还在飞的气球僵尸，并驱散迷雾 24 秒。已落地的僵尸需要另外对付。"
    DefensePlant.SPLITPEA -> "分裂豆向前发射一颗豌豆；后方出现僵尸时，会向后连射两颗。"
    DefensePlant.STARFRUIT -> "杨桃从自身位置向左、上、下及右上/右下五个方向发射星星。"
    DefensePlant.PUMPKIN -> "可先放南瓜头，再在里面种植物，也可罩在已有植物外。南瓜头会先承受啃咬。"
    DefensePlant.MAGNET -> "白天用咖啡豆唤醒。可吸走周围 7 列、5 行内的铁桶、铁门、橄榄球头盔、矿工镐、小丑盒、跳跳杆和梯子。吸到后休息 15 秒。"
    DefensePlant.CABBAGE -> "日夜都能抛投卷心菜，弹道可越过屋顶斜坡。"
    DefensePlant.FLOWERPOT -> "草地、泳池岸边和屋顶都能放花盆。屋顶植物需要花盆承载，空盆也会被僵尸啃咬。"
    DefensePlant.KERNEL -> "日夜都能抛投玉米，约 25% 概率改抛黄油，造成更高伤害并定身 5 秒。"
    DefensePlant.COFFEE -> "咖啡豆唤醒一株沉睡蘑菇；点选咖啡豆后再点蘑菇所在格，不额外占格。"
    DefensePlant.GARLIC -> "大蒜被啃食后会改变僵尸的行进路线。"
    DefensePlant.UMBRELLA -> "叶子保护伞保护周围 3×3 格的植物，挡住蹦极僵尸抓取和投篮僵尸的篮球。"
    DefensePlant.MARIGOLD -> "金盏花周期产出金币；本模式以答题晶体代替金币。"
    DefensePlant.MELON -> "西瓜投手抛出西瓜，对命中点附近同一行的 3×1 范围造成溅射。"
    DefensePlant.GATLING -> "机枪豌豆每轮连续发射四颗豌豆。"
    DefensePlant.TWINSUN -> "双子向日葵每个生产周期产出两份阳光；本模式对应两颗答题晶体。"
    DefensePlant.GLOOM -> "以自己为中心，向 3×3 的九宫格连续喷烟 4 次，每次造成 20 点伤害。白天需要咖啡豆唤醒。"
    DefensePlant.CATTAIL -> "香蒲必须种在荷叶上；每轮发射两枚追踪尖刺，优先攻击空中僵尸。"
    DefensePlant.WINTERMELON -> "由西瓜投手升级，日夜都能抛出冰西瓜，对同一行 3×1 范围造成伤害并减速。"
    DefensePlant.GOLDMAGNET -> "由磁力菇升级，日夜都能自动收集金盏花产出的星币并换成阳光。"
    DefensePlant.SPIKEROCK -> "地刺王比地刺耐久和伤害更高；撞上冰车时摧毁车辆并保留下来。"
    DefensePlant.COB -> "两台同一行相邻的玉米投手可合成玉米加农炮；装填 34.75 秒后点选炮台和落点，造成 3×3 爆炸。"
    DefensePlant.IMITATER -> "可以。刚种下向日葵，原卡还在冷却时，也能用模仿者再种一株。种下时再花 ${DefensePlant.SUN.cost} 阳光，两张卡分别冷却。"
}

private fun DefensePlant.useText() = when (this) {
    DefensePlant.LILYPAD, DefensePlant.TANGLE, DefensePlant.SEASHROOM -> "只能部署在中间水域。普通植物要先在同格种荷叶。"
    DefensePlant.CATTAIL -> "在中央水路的荷叶上升级，升级后替换荷叶。"
    DefensePlant.PUMPKIN -> "陆地可直接种，屋顶先放花盆。水路在荷叶或香蒲上使用。玉米加农炮不能套南瓜头。"
    DefensePlant.COFFEE -> "先种任一沉睡蘑菇，再选咖啡豆并点蘑菇所在格。"
    DefensePlant.COB -> "先在同一行相邻种两株玉米投手，再选玉米加农炮卡并点其中一株升级。"
    DefensePlant.IMITATER -> "选卡时带上模仿者和想复制的普通植物。\n① 点模仿者 → ② 点目标卡（如向日葵）→ ③ 点可种植的格子。\n每次使用都要重新选目标。"
    DefensePlant.GRAVE -> "点击有墓碑的格子部署。"
    DefensePlant.PLANTERN -> "可在无雾战场种植。战场有雾时照亮周围 5×7 格。"
    DefensePlant.FLOWERPOT -> "放在屋顶或陆地空格，之后可在盆内种植物。水面使用荷叶。"
    DefensePlant.UMBRELLA -> "各战场按普通植物的地形规则种植，保护周围 3×3 格免受蹦极和篮球攻击。"
    DefensePlant.SPIKEWEED -> "直接种在陆地上，屋顶、花盆、荷叶和水路无法部署。"
    else -> upgradeBase?.let { "选中卡片后点击已有的${it.title}进行升级。" }
        ?: "选中卡片后点高亮格种下。阳光不足、冷却中或地形不符时会提示原因。"
}

private fun DefensePlant.counterText() = when (kind) {
    PlantKind.GENERATOR, PlantKind.TWIN_GENERATOR -> "不造成攻击伤害；需要搭配射手或坚果墙等防御植物保护。"
    PlantKind.WALL, PlantKind.PUMPKIN -> "只能拖延僵尸，无法将其消灭；空中僵尸与特殊攻击需其他应对。"
    PlantKind.SUPPORT, PlantKind.AQUATIC, PlantKind.TORCH, PlantKind.COFFEE,
    PlantKind.GARLIC, PlantKind.UMBRELLA, PlantKind.UPGRADE -> guideText()
    else -> "注意目标路线、射程和敌方特殊抗性；图鉴条目说明本关生效限制。"
}

private fun ZombieKind.roleLabel() = when (behavior) {
    ZombieBehavior.WALK -> "普通推进"
    ZombieBehavior.FAST -> "高速推进"
    ZombieBehavior.ARMOR, ZombieBehavior.SHIELD -> "护甲突破"
    ZombieBehavior.VAULT, ZombieBehavior.POGO -> "跳跃越障"
    ZombieBehavior.RAGE -> "失去护甲后加速"
    ZombieBehavior.SUMMON -> "召唤增援"
    ZombieBehavior.DIVE -> "水域潜行"
    ZombieBehavior.CRUSH, ZombieBehavior.GIANT -> "重型碾压"
    ZombieBehavior.SLED -> "水域滑行"
    ZombieBehavior.EXPLODE -> "近程爆炸"
    ZombieBehavior.AIRBORNE -> "空中单位"
    ZombieBehavior.BUNGEE -> "空中抓取"
    ZombieBehavior.DIGGER -> "地下绕行"
    ZombieBehavior.LADDER -> "架梯越障"
    ZombieBehavior.CATAPULT -> "远程投射"
    ZombieBehavior.YETI -> "限时撤离"
    ZombieBehavior.BOSS -> "首领攻击"
}

private fun ZombieKind.guideText() = when (this) {
    ZombieKind.DRIFTER -> "普通僵尸沿所在行前进，遇到植物会停下啃食。"
    ZombieKind.SIGNAL -> "旗帜僵尸标记僵尸进攻波次；本模式按普通僵尸速度和耐久处理。"
    ZombieKind.SHELL -> "路障僵尸的路障提供额外耐久，先于本体承受伤害。路障不是金属，磁力菇无法吸走；被击碎后只剩普通僵尸。"
    ZombieKind.VAULT -> "撑杆僵尸会跳过遇到的第一个植物，落地后失去撑杆并以普通速度前进。"
    ZombieKind.HEAVY -> "铁桶僵尸的铁桶提供大量额外耐久；铁桶可被打掉，也可被磁力菇吸走。"
    ZombieKind.DASHER -> "旗帜僵尸领头后，它会随大波登场，沿这一行快速推进。"
    ZombieKind.NEWSPAPER -> "读报僵尸先由报纸吸收伤害；报纸被打掉后会停顿片刻，再进入愤怒状态并加速。报纸不是金属。"
    ZombieKind.SCREEN -> "铁门僵尸的金属铁门先承受普通豌豆伤害；大喷菇、投手、地刺和爆炸可绕过铁门直接伤本体，磁力菇能吸走铁门。夜间墓园会出现它。"
    ZombieKind.FOOTBALL -> "橄榄球僵尸移动很快，头盔提供额外耐久；头盔可被打掉或被磁力菇吸走。"
    ZombieKind.DANCER -> "舞王会在前后左右召唤伴舞，定期补齐空位。边界外和水路不会出现伴舞。"
    ZombieKind.BACKUP -> "伴舞僵尸跟随舞王僵尸出现；本模式沿普通路线推进。"
    ZombieKind.DUCK -> "鸭子救生圈僵尸只能在水面行进，是水路的基础僵尸。"
    ZombieKind.SNORKEL -> "潜行时只露出呼吸管和面镜上沿，普通直线豌豆打不到它。停下吃植物时会浮出水面。"
    ZombieKind.ZAMBONI -> "冰车僵尸以高耐久快速碾过植物；普通地刺会与它同归于尽，地刺王能摧毁它并保留下来。"
    ZombieKind.BOBSLED -> "四人乘雪橇沿冰道滑行。雪橇被打坏或滑到冰道尽头后，队员下车，各自行走和啃食。可在下车前用火爆辣椒整队清除。"
    ZombieKind.DOLPHIN -> "海豚骑士僵尸会跃过第一个植物；失去海豚后速度降至普通僵尸水平。"
    ZombieKind.JACK -> "小丑盒会在途中打开。从罐子里出来时立刻开盒，闪光后炸开周围九格的植物和罐子。磁力菇吸走盒子就能阻止爆炸。"
    ZombieKind.BALLOON -> "气球能飞过地面防线。仙人掌或香蒲一刺就能扎破气球，落在草地上会改为步行，落入泳池会沉没。"
    ZombieKind.DIGGER -> "入场就在地下向左挖，到了左端才钻出，转身向右吃植物。磁力菇吸走镐后会在原地钻出，继续向左走。已就绪的土豆地雷可以拦截。"
    ZombieKind.POGO -> "跳跳僵尸会连续借跳跳杆越过普通植物；高坚果挡住它，磁力菇吸走跳杆后它失去跳跃并减速。"
    ZombieKind.YETI -> "雪人僵尸生命值高、速度较快；出现一段时间后会尝试向右撤离。"
    ZombieKind.BUNGEE -> "蹦极僵尸从空中垂下并抓走一株植物，然后飞回；叶子保护伞覆盖时会挡住它。"
    ZombieKind.LADDER -> "扶梯僵尸把梯子架在坚果墙、高坚果或南瓜头上。其他植物照常啃咬，磁力菇能移走梯子。"
    ZombieKind.CATAPULT -> "投篮车停下后瞄准本行最靠家的植物，投完 20 个球会继续前进。用叶子保护伞挡球，或在车轮下铺地刺。"
    ZombieKind.GIANT -> "巨人会砸毁拦路的植物。生命降到一半或更低时，若还在从左数第六列或更远，会把背上的小鬼扔到后排。每只巨人只能扔一次。"
    ZombieKind.IMP -> "小鬼僵尸体型小、生命较低但移动很快，常由巨人僵尸召唤。"
    ZombieKind.BOSS -> "自由白天屋顶的移动首领会投射篮球，半血投出两只小鬼。冒险 5-10 和迷你第 20 关的机甲固定在右侧。低头时可集火，观察顶部血条和倒计时。"
}

private fun ZombieKind.counterText() = when (behavior) {
    ZombieBehavior.AIRBORNE -> "使用仙人掌、香蒲、三叶草或范围攻击；普通豌豆通常无法命中。"
    ZombieBehavior.DIVE -> "使用投手、范围攻击或水生植物；潜水僵尸在水下时普通豌豆无法命中。"
    ZombieBehavior.SHIELD -> "使用大喷菇、投手、地刺或爆炸绕过铁门；磁力菇可吸走铁门。"
    ZombieBehavior.VAULT, ZombieBehavior.POGO -> "用地刺或范围攻击布防；磁力菇可吸走跳跳僵尸的跳跳杆。"
    ZombieBehavior.CRUSH, ZombieBehavior.GIANT, ZombieBehavior.BOSS, ZombieBehavior.ARMOR -> "用穿透、减速、爆发和地刺组合处理厚护甲/高生命。"
    ZombieBehavior.SUMMON -> "尽快集中火力击败召唤者，减少随行单位累积。"
    else -> "观察它所在路线，使用持续输出并为高生命目标准备减速或爆发。"
}
