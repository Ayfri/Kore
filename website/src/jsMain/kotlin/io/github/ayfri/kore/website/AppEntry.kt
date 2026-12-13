package io.github.ayfri.kore.website

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.core.App
import com.varabyte.kobweb.core.KobwebApp
import com.varabyte.kobweb.core.init.InitKobweb
import com.varabyte.kobweb.core.init.InitKobwebContext
import io.github.ayfri.kore.website.components.common.BrandIconStyle
import io.github.ayfri.kore.website.components.common.ButtonStyle
import io.github.ayfri.kore.website.components.common.TabsStyle
import io.github.ayfri.kore.website.components.layouts.PageTransitions
import io.github.ayfri.kore.website.pages.PageNotFound
import org.jetbrains.compose.web.css.Style

@App
@Composable
fun AppEntry(content: @Composable () -> Unit) {
	KobwebApp {
		Style(GlobalStyle)
		Style(BrandIconStyle)
		Style(ButtonStyle)
		Style(TabsStyle)
		content()
	}
}

@InitKobweb
fun initKobweb(context: InitKobwebContext) {
	context.router.setErrorPage {
		PageNotFound()
	}
	PageTransitions.install()
}
