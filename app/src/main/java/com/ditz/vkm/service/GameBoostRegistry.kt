package com.ditz.vkm.service

/** VKM ships without Game Boost; manual tuning always owns the nodes. */
object GameBoostRegistry {
    fun ownsTuning(): Boolean = false
}
