package com.calendarmods

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.mods.themes.StudioFiles
import org.mods.themes.ThemeFeed

object StudioStoreCheck {
    @JvmStatic fun install(context: Context, item: ThemeFeed.Item, endpoint: String) = runBlocking {
        check(BuildConfig.THEME_ORIGIN == endpoint)
        val repo = ThemeRepository.get(context)
        repo.refresh()
        repo.applyOffer(context, item.id) {}
        val installed = ThemeRepository.reopen(context).inventory.value.installed.single { it.theme.id == item.id }
        check(installed.fontFamilies.size == 2 && installed.theme.version == item.version)
    }
    @JvmStatic fun reset(context: Context, item: ThemeFeed.Item) = runBlocking {
        val repo = ThemeRepository.get(context)
        val theme = repo.inventory.value.local.getValue(item.id)
        ThemeStyleStore(context).reset(theme)
        check(!StudioFiles.custom(context, item.id))
        StudioFiles.override(context,item.id,"","")
        repo.uninstall(item.id)
        repo.add(item.id)
        check(!StudioFiles.custom(context, item.id))
    }
}
