package com.example.reel_reps.ui.pixel

import androidx.compose.ui.graphics.Color
import com.example.reel_reps.core.game.Rarity

/**
 * UI spec 1.2. The [number] on Rare and Epic differs from the mockup's ink, which is too weak there to
 * be read: black on sea is 5.6:1, white on violet 4.7:1.
 */
enum class RarityLook(
    val title: String,
    /** A tile's frame, the ground of its number and its pips. */
    val frame: Color,
    val number: Color,
    val chipGround: Color,
    val chipText: Color,
    /** The two colours of the rays behind a catch. */
    val rayA: Color,
    val rayB: Color,
) {
    Common(
        "Common", frame = Pal.steel, number = Pal.ink, chipGround = Pal.mist, chipText = Pal.ink,
        rayA = Pal.sand, rayB = Pal.white,
    ),
    Uncommon(
        "Uncommon", frame = Pal.leaf, number = Pal.ink, chipGround = Pal.leaf, chipText = Pal.ink,
        rayA = Pal.leaf, rayB = Pal.yellow,
    ),
    Rare(
        "Rare", frame = Pal.sea, number = Pal.black, chipGround = Pal.navy, chipText = Pal.white,
        rayA = Pal.aqua, rayB = Pal.white,
    ),
    Epic(
        "Epic", frame = Pal.violet, number = Pal.white, chipGround = Pal.plum, chipText = Pal.white,
        rayA = Pal.pink, rayB = Pal.peach,
    ),
    Legendary(
        "Legendary", frame = Pal.amber, number = Pal.ink, chipGround = Pal.amber, chipText = Pal.ink,
        rayA = Pal.amber, rayB = Pal.yellow,
    ),
    Abyssal(
        "Abyssal", frame = Pal.wine, number = Pal.white, chipGround = Pal.ink, chipText = Pal.pink,
        rayA = Pal.plum, rayB = Pal.violet,
    ),
}

val Rarity.look: RarityLook
    get() = when (this) {
        Rarity.COMMON -> RarityLook.Common
        Rarity.UNCOMMON -> RarityLook.Uncommon
        Rarity.RARE -> RarityLook.Rare
        Rarity.EPIC -> RarityLook.Epic
        Rarity.LEGENDARY -> RarityLook.Legendary
        Rarity.ABYSSAL -> RarityLook.Abyssal
    }
