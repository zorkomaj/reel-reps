package com.example.reel_reps.ui.pixel

import com.example.reel_reps.core.library.MuscleGroup

/** The mockup pairs chest with push and triceps with pull; the rest follow the routines' icons. */
internal val MuscleGroup.icon: Icon
    get() = when (this) {
        MuscleGroup.CHEST, MuscleGroup.SHOULDERS -> Icon.push
        MuscleGroup.BACK, MuscleGroup.ARMS -> Icon.pull
        MuscleGroup.LEGS -> Icon.legs
        MuscleGroup.CORE -> Icon.bell
    }
