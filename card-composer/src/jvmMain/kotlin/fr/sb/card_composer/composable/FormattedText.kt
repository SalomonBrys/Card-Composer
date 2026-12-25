package fr.sb.card_composer.composable

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration


private val ftToken = Regex("""\\<|<(?<type>[/!#@])?(?<commands>[a-zA-Z0-9_|,/!#@:*+-]+)>""")

/**
 * A utility class for formatting annotated text. The `TextFormatter` uses token-based parsing
 * to apply styles, custom builds, and inline content to a text. Styles can be applied using
 * predefined span styles or custom definitions. Additionally, Unicode symbols and inline content
 * can also be rendered within the formatted text.
 *
 * This class supports a builder pattern to define styles and custom rendering logic
 * by associating unique identifiers with specific span styles or rendering functions.
 *
 * ## Token Types
 *
 * The formatter supports the following token types within angle brackets `<>`:
 *
 * - **Style Start**: `<id>` or `<id:argument>` - Starts applying a style with the given id and optional argument
 * - **Style End**: `</id>` - Ends the style with the given id
 * - **End Any**: `<//>` - Ends the most recently started style
 * - **End All**: an end tag whose id is `*` - Ends all currently active styles
 * - **Inline Content**: `<!id>` - Inserts inline content with the given id
 * - **Unicode**: `<#hexcode>` - Inserts a Unicode character using UTF-32 hexadecimal code
 * - **Custom Build**: `<@id>` or `<@id:argument>` - Executes a custom build function with the given id and optional argument
 * - **Multiple Commands**: `<cmd1,cmd2,cmd3>` - Multiple commands can be combined in a single token separated by commas
 *
 * A `<` preceded by a backslash is inserted as is: `\<b>` displays `<b>`.
 *
 * ## Predefined Styles
 * 
 * - `b` - Bold text
 * - `i` - Italic text
 * - `s` - Strikethrough text
 *
 * @constructor Initializes the `TextFormatter` with an optional builder block to configure
 * custom styles and builds.
 *
 * @param build A configuration block for initializing styles and custom builds.
 */
public class TextFormatter(build: Builder.() -> Unit = {}) {

    public typealias SpanStyleProvider = (String?) -> SpanStyle

    public typealias CustomBuild = AnnotatedString.Builder.(String?) -> Unit

    public class Builder internal constructor(
        private val styles: MutableMap<String, SpanStyleProvider>,
        private val customBuilds: MutableMap<String, CustomBuild>,
    ) {
        internal var warningHandler: (String) -> Unit = { System.err.println("TextFormatter: $it") }

        public fun style(id: String, styleProvider: SpanStyleProvider) {
            styles[id] = styleProvider
        }
        public fun customBuild(id: String, build: CustomBuild) {
            customBuilds[id] = build
        }

        /** Replaces what is done with warnings about malformed texts, which are printed to the error output by default. */
        public fun onWarning(handler: (message: String) -> Unit) {
            warningHandler = handler
        }
    }

    private val styles: Map<String, SpanStyleProvider>
    private val customBuilds: Map<String, CustomBuild>
    private val warningHandler: (String) -> Unit

    init {
        val styles = HashMap<String, SpanStyleProvider>()
        val customBuilds = HashMap<String, CustomBuild>()
        val builder = Builder(styles, customBuilds)
        builder.style("b") { SpanStyle(fontWeight = FontWeight.Bold) }
        builder.style("i") { SpanStyle(fontStyle = FontStyle.Italic) }
        builder.style("s") { SpanStyle(textDecoration = TextDecoration.LineThrough) }
        builder.build()
        this.styles = styles
        this.customBuilds = customBuilds
        this.warningHandler = builder.warningHandler
    }

    private sealed interface Token {
        data class Start(val id: String, val argument: String?) : Token
        data class End(val id: String) : Token
        data object EndLast : Token
        data object EndAll : Token
        data class InlineContent(val id: String) : Token
        data class Text(val text: String) : Token
        data class Custom(val id: String, val argument: String?) : Token
        data class Unicode(val code: Int) : Token
    }

    // Surrogates are only halves of a character
    private fun Int.isUnicodeCharacter() = Character.isValidCodePoint(this) && this !in 0xD800..0xDFFF

    private fun tokenize(text: String, warning: (String) -> Unit): List<Token> = buildList {
        var position = 0
        ftToken.findAll(text).forEach { match ->
            if (match.range.first != position) {
                add(Token.Text(text.substring(position, match.range.first)))
            }
            position = match.range.last + 1
            if (match.value == "\\<") {
                add(Token.Text("<"))
                return@forEach
            }
            val commands = match.groups["commands"]!!.value.split(",")
            commands.filter { it.isNotEmpty() }.forEach { command ->
                val split = command.split(':', limit = 2)
                val id = split[0]
                val argument = split.getOrNull(1)

                fun ignoreArgument(tag: String) {
                    if (argument != null) warning("Argument '$argument' is ignored on $tag tag '$id'")
                }

                when (match.groups["type"]?.value) {
                    null ->
                        if (id == "*" || id == "/") warning("Style id cannot be '*' or '/'")
                        else add(Token.Start(id, argument))
                    "/" -> {
                        ignoreArgument("end")
                        add(
                            when (id) {
                                "/" -> Token.EndLast
                                "*" -> Token.EndAll
                                else -> Token.End(id)
                            }
                        )
                    }
                    "!" -> {
                        ignoreArgument("inline content")
                        add(Token.InlineContent(id))
                    }
                    "#" -> {
                        ignoreArgument("unicode")
                        val code = id.toIntOrNull(16)?.takeIf { it.isUnicodeCharacter() }
                        if (code == null) warning("Invalid unicode code '$id'")
                        else add(Token.Unicode(code))
                    }
                    "@" -> add(Token.Custom(id, argument))
                }
            }
        }
        if (position < text.length) {
            add(Token.Text(text.substring(position)))
        }
    }

    public fun append(builder: AnnotatedString.Builder, text: String) {
        fun warning(message: String) = warningHandler("$message in \"$text\"")

        val tokens = tokenize(text, ::warning)
        // Styles are pushed when their tag is opened, so that an inner style overrides the styles around it.
        // A null index means that the style is unknown: it is tracked only to match its end tag.
        class Started(val token: Token.Start, val index: Int?)
        val started = ArrayList<Started>()

        fun start(token: Token.Start) {
            val styleProvider = styles[token.id]
            if (styleProvider == null) warning("Unknown style id '${token.id}'")
            started.add(Started(token, styleProvider?.let { builder.pushStyle(it(token.argument)) }))
        }

        // The builder can only close its last style, so this also closes the styles opened after the first closed one.
        fun closeFrom(position: Int) {
            val closed = started.subList(position, started.size)
            closed.firstNotNullOfOrNull { it.index }?.let { builder.pop(it) }
            closed.clear()
        }

        fun end(position: Int) {
            val following = started.drop(position + 1).map { it.token }
            closeFrom(position)
            following.forEach { start(it) }
        }

        tokens.forEach { token ->
            when (token) {
                is Token.Text -> builder.append(token.text)
                is Token.Unicode -> builder.append(Character.toString(token.code))
                is Token.InlineContent -> builder.appendInlineContent(token.id)
                is Token.Custom -> {
                    val build = customBuilds[token.id]
                    if (build == null) warning("Unknown custom build '${token.id}'")
                    else build(builder, token.argument)
                }
                is Token.Start -> start(token)
                is Token.End -> {
                    val position = started.indexOfLast { it.token.id == token.id }
                    if (position == -1) warning("Unexpected end of style '${token.id}'")
                    else end(position)
                }
                Token.EndLast -> {
                    if (started.isEmpty()) warning("Unexpected end of any style")
                    else end(started.lastIndex)
                }
                Token.EndAll -> closeFrom(0)
            }
        }

        closeFrom(0)
    }
}

public fun AnnotatedString.Builder.append(formatter: TextFormatter, text: String): Unit = formatter.append(this, text)

public fun TextFormatter.formatted(text: String): AnnotatedString = buildAnnotatedString { append(this, text) }
