package com.aveonix.core

import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.front.matter.YamlFrontMatterExtension
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.heading.anchor.HeadingAnchorExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer

/** GitHub-style Markdown to HTML. Raw HTML is kept, so show the result with scripts off. */
object Markdown {
    private val extensions = listOf(
        AutolinkExtension.create(), YamlFrontMatterExtension.create(), StrikethroughExtension.create(),
        TablesExtension.create(), HeadingAnchorExtension.create(), TaskListItemsExtension.create(),
    )
    private val parser = Parser.builder().extensions(extensions).build()
    private val renderer = HtmlRenderer.builder().extensions(extensions).build()

    fun html(text: String): String = renderer.render(parser.parse(text))
}
