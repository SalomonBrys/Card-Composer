# Card Composer

Card Composer is a library for creating and printing board game cards using Compose Desktop. It provides a specialized unit system for physical printing, a theme system tailored for cards, and powerful text formatting tools.

## Getting Started

Card Composer is a side project and is **not published to Maven Central**. You can use it in your project in one of two ways:

### Using GitHub Packages

To use Card Composer via GitHub Packages, add the repository and the dependency to your `build.gradle.kts`:

```kotlin
repositories {
    maven {
        url = uri("https://maven.pkg.github.com/salomonbrys/card-composer")
        credentials {
            username = "YOUR_GITHUB_USERNAME"
            password = "YOUR_GITHUB_TOKEN" // A classic Personal Access Token with 'read:packages' scope
        }
    }
}

dependencies {
    implementation("fr.sb.card-composition:card-composer:{VERSION}")
}
```

### Building Locally

If you prefer not to use GitHub Packages, you can clone the repository and install it to your local Maven repository:

1. Clone the repository:
   ```bash
   git clone https://github.com/salomonbrys/Card-Composer.git
   ```
2. Navigate to the directory and run the publish task:
   ```bash
   cd Card-Composer
   ./gradlew card-composer:publishToMavenLocal
   ```
3. In your own project's `build.gradle.kts`, ensure you have `mavenLocal()` in your repositories and add the dependency:

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("fr.sb.card-composition:card-composer:{VERSION}")
}
```

## Demo

A complete demo project is available in the [`Demo-Deck`](Demo-Deck) directory. It demonstrates how to create various types of cards and how to use the export system.

## Measure System

When designing cards for print, standard `dp` or `sp` units can be confusing. Card Composer uses a system where **1 dp = 1 sp = 1 pt** (PostScript point, 1/72 inch).

To make it easier to work with physical dimensions, several extension properties are provided in the `fr.sb.card_composer` package:

- `.mm`: Converts millimeters to points.
- `.inch`: Converts inches to points.
- `.pt`: Explicitly uses points.

Example:
```kotlin
val cardWidth = 63.mm
val margin = 0.25.inch
```

## Creating and Organizing Cards

Cards are defined using the `Card` data class. Each card has a name, a size, a theme, a back, an optional group, and a [number of copies](#number-of-copies).

```kotlin
val myCard = Card(
    size = CardSize.Poker.portrait,
    theme = myTheme,
    name = "Fireball",
    group = "Spells",
    back = Card.Back(
        id = "spell-back",
        content = { SpellBackContent() }
    ),
    front = { SpellFrontContent() }
)
```

### Organizing with Groups
The `group` property is used by exporters to organize files. For example, the PNG exporter will create a sub-directory for each group, keeping your exported card faces neatly organized.

For the PDF exporter, all cards of a given group must be of the same size and orientation.

## Theming: Use CardTheme instead of Material

While you *can* use Material Design components, they are often not suited for game card design. Card Composer provides a dedicated `CardTheme` that focuses on card backgrounds and base text styles.

Avoid using `MaterialTheme` as it brings in many defaults (like primary colors and typography) that might interfere with your card's look. Instead, use `CardTheme.current` to access your card's specific theme properties.

```kotlin
val customTheme = CardTheme(
    cardBackground = Color.White,
    textStyle = TextStyle(fontFamily = myFont, fontSize = 10.pt)
)

// In your card content:
Box(Modifier.background(CardTheme.current.cardBackground)) {
    Text("Hello") // This is fr.sb.card_composer.composable.Text, which uses CardTheme.current.textStyle as default.
}
```

## Card Back ID and PNG Export

The `Card.Back` class has an `id` property. This ID is crucial when exporting to PNG:

1. **If `id` is null**: The exporter assumes this card has a unique back. It will export it as `CardName - Back.png`.
2. **If `id` is provided**: The exporter treats it as a shared back. It will export only one file named `Back - {id}.png`, in the root of the output directory, for all cards sharing that same ID. These cards must have the same size, and their backs the same content. This is much more efficient for professional printing services where many cards share the same back design.

## Number of Copies

The `count` property of `Card` is the number of copies of the card, `1` by default. A card with a count of `0` is not exported.

- The **PDF** export prints each card as many times as requested.
- The **PNG** export creates one file per face. If a card has a count other than `1`, it also creates a `Cards.csv` file that lists the count of every card.

## FormattedText

The `FormattedText` utility allows you to use a simple tag-based syntax for rich text within your cards.

### Syntax
- **Styles**: `<b>Bold</b>`, `<i>Italics</i>`, `<s>Strikethrough</s>`.
- **Custom Styles**: `<myStyle>Custom</myStyle>`, or `<myStyle:argument>Custom</myStyle>` to pass an argument (requires configuration in `TextFormatter`).
- **Unicode**: `<#2665>` (Inserts ♥).
- **Inline Content**: `<!icon_id>` (Inserts a Composable placeholder, which must be provided in the `inlineContent` parameter of `Text`).
- **Custom Builds**: `<@id>` or `<@id:argument>` (Runs a function that appends to the text, configured in `TextFormatter`).
- **Multiple Commands**: `<b,i>` is the same as `<b><i>`.
- **Closing tags**: `<//>` closes the last opened tag, `</*>` closes all tags.
- **Escaping**: `\<` inserts a literal `<` (written `"\\<"` in a Kotlin string).

### Usage
```kotlin
val formatter = TextFormatter()
Text(formatter.formatted("This is <b>bold</b> and this is <#2665>."))
```

Styles, custom builds and inline contents are configured as follows:

```kotlin
val formatter = TextFormatter {
    style("color") { argument ->
        SpanStyle(color = if (argument == "red") Color.Red else Color.Blue)
    }
    customBuild("cost") { argument -> append("$argument gold") }
}

Text(
    text = formatter.formatted("<color:red>Pay</color> <@cost:3> <!coin>"),
    inlineContent = mapOf(
        "coin" to InlineTextContent(Placeholder(10.sp, 10.sp, PlaceholderVerticalAlign.Center)) {
            Image(Path("coin.png"))
        }
    ),
)
```

## TextFlow

`TextFlow` displays a text that flows around obstacles, such as an image that overlaps the text box of a card. It accepts the same styling parameters as `Text`, and the result of a `TextFormatter`.

```kotlin
TextFlow(
    text = formatter.formatted("When you trade, <b>gain</b> one more gold."),
    verticalAlignment = Alignment.CenterVertically,
    autoSize = TextFlowAutoSize(minFontSize = 5.sp, maxFontSize = 9.sp),
) {
    Image(
        path = Path("coins.png"),
        modifier = Modifier
            .size(12.mm)
            .obstacle(Alignment.BottomStart, shape = CircleShape, margin = 1.mm)
    )
}
```

- **Obstacles** are the composables in the lambda. Place them with `Modifier.obstacle`: its `offset` moves them, its `margin` keeps the text away, and its `side` chooses on which sides of the obstacle the text can be.
- **Shape**: the text follows the `shape` of an obstacle, a rectangle by default. Use `SilhouetteShape(imageBitmap)` to follow an image with a transparent background.
- **Automatic size**: `autoSize` uses the largest font size with which the text fits.
- **Space**: `TextFlow` takes all the available space. A text that does not fit is drawn below its bottom, which `onTextLayout` reports with `hasOverflow`.

## Images

It is highly recommended to use `fr.sb.card_composer.composable.Image` rather than `androidx.compose.foundation.Image` for several reasons:

- **No `contentDescription`**: Since this library is focused on print, accessibility descriptions are not required.
- **High Quality**: `filterQuality` is set to `FilterQuality.High` by default, which is essential for high-quality print output.

### Image Sources

You can display images from two main sources:

- **Compose Resources**: Use standard Compose resources.
- **External Files**: Use `java.nio.file.Path` to load images from the file system.

### SVG Support

SVG files are supported when loaded as **external files** (via `Path`). However, they are **not supported** when used as Compose resources.

```kotlin
// Loading an image from a path
Image(Path("path/to/image.png"))

// Loading an SVG from a path
Image(Path("path/to/illustration.svg"))
```

## Safe Margins and Content Padding

When printing cards, you must account for "bleed" (extra area that will be cut) and "safe zones" (area where important content should stay).

- **Bleed**: `CardSize.bleed` is the area printed beyond the cut line. It is set to **3.18mm** (approx. 1/8 inch), which is the standard used by many professional printers.
- **Safe Margin**: `CardSize.safeMargin` is the area inside the cut line that may be cut because of printing imprecision. It is also set to **3.18mm**.
- **Full Size**: `CardSize.fullSize(size)` calculates the total dimensions of a card, including the bleed on all sides. This is the area that your card content fills.
- **Safe Padding**: `CardSize.safePadding` (which is `bleed + safeMargin`) is the recommended padding, from the edge of the bleed, to keep text and icons away from the cut line.

It is highly recommended to wrap your card content in a `Box` with safe padding:

```kotlin
Card(
    front = {
        Box(Modifier.padding(CardSize.safePadding)) {
            // Your important content here
        }
    }
)
```

## Previewing and Exporting: `cardComposerApplication`

Card Composer provides a built-in Compose Desktop application to preview your cards and export them to PNG or PDF.

To use it, create a `main` function in your JVM target:

```kotlin
fun main() = cardComposerApplication(
    title = "My Awesome Game",
    cards = {
        listOf(
            myFirstCard,
            mySecondCard,
            // ...
        )
    }
)
```

This will open a window where you can:
- Browse through all your defined cards.
- Toggle between light and dark mode for the UI.
- Export all cards or specific groups to PNG or PDF using the export dialog.

## License

Card Composer and its demo deck, including the illustrations, are available under the [MIT License](LICENSE).
