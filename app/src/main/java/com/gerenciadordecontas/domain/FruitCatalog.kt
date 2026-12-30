package com.gerenciadordecontas.domain

import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitType.BEAST
import com.gerenciadordecontas.domain.FruitType.ELEMENTAL
import com.gerenciadordecontas.domain.FruitType.NATURAL
import com.gerenciadordecontas.domain.Rarity.COMMON
import com.gerenciadordecontas.domain.Rarity.LEGENDARY
import com.gerenciadordecontas.domain.Rarity.MYTHICAL
import com.gerenciadordecontas.domain.Rarity.RARE
import com.gerenciadordecontas.domain.Rarity.UNCOMMON

/**
 * Every fruit that can exist as a physical fruit in Blox Fruits, cheapest first, as listed by the
 * Blox Fruits Wiki in December 2026 (Update 31).
 *
 * To add a fruit: drop its image in `res/drawable-nodpi/fruit_<id>.webp` and add a line here.
 * The [Fruit.id] is what the database stores, so never change the id of a fruit that was released.
 */
object FruitCatalog {

    val all: List<Fruit> = listOf(
        // Common
        Fruit("rocket", "Rocket", "Foguete", COMMON, NATURAL, R.drawable.fruit_rocket, beli = 5_000, robux = 50, aliases = "kilo"),
        Fruit("spin", "Spin", "Giro", COMMON, NATURAL, R.drawable.fruit_spin, beli = 7_500, robux = 75),
        Fruit("blade", "Blade", "Lâmina", COMMON, NATURAL, R.drawable.fruit_blade, beli = 30_000, robux = 100, aliases = "chop corte"),
        Fruit("spring", "Spring", "Mola", COMMON, NATURAL, R.drawable.fruit_spring, beli = 60_000, robux = 180),
        Fruit("bomb", "Bomb", "Bomba", COMMON, NATURAL, R.drawable.fruit_bomb, beli = 80_000, robux = 220),
        Fruit("smoke", "Smoke", "Fumaça", COMMON, ELEMENTAL, R.drawable.fruit_smoke, beli = 100_000, robux = 250),
        Fruit("spike", "Spike", "Espinho", COMMON, NATURAL, R.drawable.fruit_spike, beli = 180_000, robux = 380),

        // Uncommon
        Fruit("flame", "Flame", "Chama", UNCOMMON, ELEMENTAL, R.drawable.fruit_flame, beli = 250_000, robux = 550, aliases = "fogo"),
        Fruit("ice", "Ice", "Gelo", UNCOMMON, ELEMENTAL, R.drawable.fruit_ice, beli = 350_000, robux = 750),
        Fruit("sand", "Sand", "Areia", UNCOMMON, ELEMENTAL, R.drawable.fruit_sand, beli = 420_000, robux = 850),
        Fruit("dark", "Dark", "Escuridão", UNCOMMON, ELEMENTAL, R.drawable.fruit_dark, beli = 500_000, robux = 950, aliases = "trevas"),
        Fruit("eagle", "Eagle", "Águia", UNCOMMON, BEAST, R.drawable.fruit_eagle, beli = 550_000, robux = 975, aliases = "falcon falcão"),
        Fruit("diamond", "Diamond", "Diamante", UNCOMMON, NATURAL, R.drawable.fruit_diamond, beli = 600_000, robux = 1_000),

        // Rare
        Fruit("light", "Light", "Luz", RARE, ELEMENTAL, R.drawable.fruit_light, beli = 650_000, robux = 1_100),
        Fruit("rubber", "Rubber", "Borracha", RARE, NATURAL, R.drawable.fruit_rubber, beli = 750_000, robux = 1_200, aliases = "gomu"),
        Fruit("ghost", "Ghost", "Fantasma", RARE, NATURAL, R.drawable.fruit_ghost, beli = 940_000, robux = 1_275, aliases = "revive"),
        Fruit("magma", "Magma", "Magma", RARE, ELEMENTAL, R.drawable.fruit_magma, beli = 960_000, robux = 1_300, aliases = "lava"),

        // Legendary
        Fruit("quake", "Quake", "Terremoto", LEGENDARY, NATURAL, R.drawable.fruit_quake, beli = 1_000_000, robux = 1_500, aliases = "tremor"),
        Fruit("buddha", "Buddha", "Buda", LEGENDARY, BEAST, R.drawable.fruit_buddha, beli = 1_200_000, robux = 1_650),
        Fruit("love", "Love", "Amor", LEGENDARY, NATURAL, R.drawable.fruit_love, beli = 1_300_000, robux = 1_700),
        Fruit("creation", "Creation", "Criação", LEGENDARY, NATURAL, R.drawable.fruit_creation, beli = 1_400_000, robux = 1_750, aliases = "barrier barreira"),
        Fruit("spider", "Spider", "Aranha", LEGENDARY, NATURAL, R.drawable.fruit_spider, beli = 1_500_000, robux = 1_800, aliases = "string teia"),
        Fruit("sound", "Sound", "Som", LEGENDARY, NATURAL, R.drawable.fruit_sound, beli = 1_700_000, robux = 1_900),
        Fruit("phoenix", "Phoenix", "Fênix", LEGENDARY, BEAST, R.drawable.fruit_phoenix, beli = 1_800_000, robux = 2_000),
        Fruit("portal", "Portal", "Portal", LEGENDARY, NATURAL, R.drawable.fruit_portal, beli = 1_900_000, robux = 2_000, aliases = "door porta"),
        Fruit("lightning", "Lightning", "Relâmpago", LEGENDARY, ELEMENTAL, R.drawable.fruit_lightning, beli = 2_100_000, robux = 2_100, aliases = "rumble raio trovão"),
        Fruit("pain", "Pain", "Dor", LEGENDARY, NATURAL, R.drawable.fruit_pain, beli = 2_300_000, robux = 2_200, aliases = "paw pata"),
        Fruit("blizzard", "Blizzard", "Nevasca", LEGENDARY, ELEMENTAL, R.drawable.fruit_blizzard, beli = 2_400_000, robux = 2_250),

        // Mythical
        Fruit("gravity", "Gravity", "Gravidade", MYTHICAL, NATURAL, R.drawable.fruit_gravity, beli = 2_500_000, robux = 2_300),
        Fruit("mammoth", "Mammoth", "Mamute", MYTHICAL, BEAST, R.drawable.fruit_mammoth, beli = 2_700_000, robux = 2_350),
        Fruit("t_rex", "T-Rex", "Tiranossauro", MYTHICAL, BEAST, R.drawable.fruit_t_rex, beli = 2_700_000, robux = 2_350, aliases = "trex dinossauro"),
        Fruit("dough", "Dough", "Massa", MYTHICAL, ELEMENTAL, R.drawable.fruit_dough, beli = 2_800_000, robux = 2_400, aliases = "mochi"),
        Fruit("shadow", "Shadow", "Sombra", MYTHICAL, NATURAL, R.drawable.fruit_shadow, beli = 2_900_000, robux = 2_425),
        Fruit("gas", "Gas", "Gás", MYTHICAL, ELEMENTAL, R.drawable.fruit_gas, beli = 3_200_000, robux = 2_500),
        Fruit("spirit", "Spirit", "Espírito", MYTHICAL, NATURAL, R.drawable.fruit_spirit, beli = 3_400_000, robux = 2_550, aliases = "soul alma"),
        Fruit("tiger", "Tiger", "Tigre", MYTHICAL, BEAST, R.drawable.fruit_tiger, beli = 5_000_000, robux = 3_000, aliases = "leopard leopardo"),
        Fruit("yeti", "Yeti", "Yeti", MYTHICAL, BEAST, R.drawable.fruit_yeti, beli = 5_000_000, robux = 3_000),
        Fruit("magnet", "Magnet", "Ímã", MYTHICAL, NATURAL, R.drawable.fruit_magnet, beli = 6_000_000, robux = 3_500),
        Fruit("venom", "Venom", "Veneno", MYTHICAL, NATURAL, R.drawable.fruit_venom, beli = 6_000_000, robux = 3_500),
        Fruit("kitsune", "Kitsune", "Kitsune", MYTHICAL, BEAST, R.drawable.fruit_kitsune, beli = 8_000_000, robux = 4_000, aliases = "raposa"),
        Fruit("control", "Control", "Controle", MYTHICAL, NATURAL, R.drawable.fruit_control, beli = 9_000_000, robux = 4_000),
        Fruit("dragon_east", "Dragon (East)", "Dragão do Leste", MYTHICAL, BEAST, R.drawable.fruit_dragon_east, beli = 15_000_000, robux = 5_000, aliases = "dragon oriental"),
        Fruit("dragon_west", "Dragon (West)", "Dragão do Oeste", MYTHICAL, BEAST, R.drawable.fruit_dragon_west, beli = 15_000_000, robux = 5_000, aliases = "dragon ocidental"),

        // Mutations: event versions of another fruit, traded and stored as fruits of their own
        Fruit("empyrean", "Empyrean", "Empíreo", MYTHICAL, BEAST, R.drawable.fruit_empyrean, mutationOf = "kitsune"),
        Fruit("fiend", "Fiend", "Demônio", MYTHICAL, BEAST, R.drawable.fruit_fiend, mutationOf = "yeti"),
        Fruit("hellfire", "Hellfire", "Fogo infernal", MYTHICAL, ELEMENTAL, R.drawable.fruit_hellfire, mutationOf = "gas"),
        Fruit("werewolf", "Werewolf", "Lobisomem", MYTHICAL, BEAST, R.drawable.fruit_werewolf, mutationOf = "tiger"),
    )

    /** The ones that the shop can have: all but the mutations. */
    val sold: List<Fruit> = all.filter { it.beli != null }

    /** The [sold] ones that are always there. */
    val alwaysSold: List<Fruit> = sold.filter { it.isAlwaysSold }

    /** The [sold] ones that come and go. */
    val rotating: List<Fruit> = sold - alwaysSold.toSet()

    private val byId = all.associateBy { it.id }
    private val byName = all.associateBy { it.name.lowercase() }

    /** Null when the id is unknown, for example in a backup made by a newer version of the app. */
    fun find(id: String): Fruit? = byId[id]

    /** By the exact name that the game shows. */
    fun named(name: String): Fruit? = byName[name.trim().lowercase()]
}
