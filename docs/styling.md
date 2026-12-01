---
title: Colors and fonts | VictorSuite
---

# Colors and fonts

VictorSuite styles the terminal with files in `~/.termux/`, the same way Termux does. The colour and font picker is built in. You do not need a separate styling app.

## In the app

- **Style** (long-press the terminal) opens the in-app picker. Choose a colour theme or a font. **Victorious Neon** is the default selection in the colour list. The bundled fonts are Cascadia Code, Fira Code, Hack, JetBrains Mono, Source Code Pro, and Ubuntu Mono, plus Default (built-in font). The app writes `~/.termux/colors.properties` or `~/.termux/font.ttf` and reloads the style. Long-press an item to read its licence.
- If Termux:Styling or VictorStyling (`com.termux.styling`) is installed, the in-app picker is still used. There is no plugin launch and no web-page fallback.
- **Font settings** (side menu, under Beautification/UI Functions) is a separate path that copies a chosen file to `~/.termux/font.ttf`.
- **Beautification Settings**, snowflake, particle animation, and **Clear Beautification** in the same menu change the app chrome (backgrounds and effects), not the terminal colour theme.

## Colour theme

You can also edit `~/.termux/colors.properties` by hand, then reload the style (long-press the terminal and choose **Style**, or restart the app). A typical file looks like:

```
foreground=#c8d3f5
background=#1b1d2b
cursor=#c8d3f5
color0=#1b1d2b
color1=#ff757f
# ... color2–color15
```

Invalid colour values are ignored. Victorious Neon uses background `#0B0F1A`, cyan `#00E5FF`, and magenta `#FF2BD6`.

See also the [manual](MANUAL.md).
