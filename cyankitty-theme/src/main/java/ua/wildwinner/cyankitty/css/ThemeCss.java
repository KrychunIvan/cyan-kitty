package ua.wildwinner.cyankitty.css;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.e4.ui.css.core.dom.properties.css2.CSS2FontProperties;
import org.eclipse.e4.ui.css.core.dom.properties.css2.CSS2FontPropertiesImpl;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTFontHelper;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSRule;
import org.w3c.dom.css.CSSRuleList;
import org.w3c.dom.css.CSSStyleDeclaration;
import org.w3c.dom.css.CSSStyleRule;
import org.w3c.dom.css.CSSStyleSheet;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;
import org.w3c.dom.stylesheets.StyleSheet;

import java.io.StringReader;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Resolves a named color/font from a fixed CSS theme, purely via the e4 CSS engine's parser and
 * its standalone SWT value-conversion helpers ({@link CSSSWTColorHelper}, {@link CSSSWTFontHelper}).
 * No SWT widget, Color, or Font is ever created to do this — only the parsed CSS rule matching
 * the given id selector is inspected, and plain RGB/FontData values are produced from it.
 */
@Slf4j
public final class ThemeCss {

    private static final FontData FONT_BASE = new FontData("Segoe UI", 9, SWT.NORMAL);

    private final Display display;
    private final String css;

    public ThemeCss(Display display, String css) {
        this.display = display;
        this.css = css == null ? "" : css;
    }

    public static String sanitize(String name) {
        return name.replaceAll("[^A-Za-z0-9_-]", "-");
    }

    public Optional<RGB> resolveColor(String name) {
        return declarationFor(name)
                .map(decl -> decl.getPropertyCSSValue("color"))
                .map(CSSSWTColorHelper::getRGBA)
                .map(rgba -> rgba.rgb);
    }

    public Optional<FontData> resolveFont(String name) {
        return declarationFor(name).flatMap(decl -> {
            CSS2FontProperties props = new CSS2FontPropertiesImpl();
            boolean any = setIfPresent(props::setFamily, decl.getPropertyCSSValue("font-family"));
            any |= setIfPresent(props::setSize, decl.getPropertyCSSValue("font-size"));
            any |= setIfPresent(props::setWeight, decl.getPropertyCSSValue("font-weight"));
            any |= setIfPresent(props::setStyle, decl.getPropertyCSSValue("font-style"));
            return any ? Optional.of(StandaloneCssEngine.toPixels(
                    CSSSWTFontHelper.getFontData(props, FONT_BASE), props.getSize(), display)) : Optional.empty();
        });
    }

    private static boolean setIfPresent(Consumer<CSSPrimitiveValue> setter, CSSValue value) {
        CSSPrimitiveValue primitive = asPrimitive(value);
        if (primitive == null) {
            return false;
        }
        setter.accept(primitive);
        return true;
    }

    private static CSSPrimitiveValue asPrimitive(CSSValue value) {
        if (value instanceof CSSPrimitiveValue) {
            return (CSSPrimitiveValue) value;
        }
        if (value instanceof CSSValueList && ((CSSValueList) value).getLength() > 0) {
            CSSValue first = ((CSSValueList) value).item(0);
            return first instanceof CSSPrimitiveValue ? (CSSPrimitiveValue) first : null;
        }
        return null;
    }

    private Optional<CSSStyleDeclaration> declarationFor(String name) {
        if (css.isEmpty()) {
            return Optional.empty();
        }
        // The last rule wins, as everywhere in CSS.
        // SAC normalizes a bare "#id" selector to a universal-element form "*#id".
        String selector = "#" + sanitize(name);
        try {
            StyleSheet sheet = new StandaloneCssEngine(display).parseStyleSheet(new StringReader(css));
            CSSRuleList rules = ((CSSStyleSheet) sheet).getCssRules();
            for (int i = rules.getLength() - 1; i >= 0; i--) {
                CSSRule rule = rules.item(i);
                if (rule instanceof CSSStyleRule
                        && selector.equals(((CSSStyleRule) rule).getSelectorText().replaceFirst("^\\*", ""))) {
                    return Optional.of(((CSSStyleRule) rule).getStyle());
                }
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Failed to resolve theme CSS for '{}': {}", name, e.getMessage());
            return Optional.empty();
        }
    }
}
