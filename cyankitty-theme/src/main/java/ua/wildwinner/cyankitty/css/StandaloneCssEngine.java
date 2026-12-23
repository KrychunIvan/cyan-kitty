package ua.wildwinner.cyankitty.css;

import org.eclipse.e4.ui.css.core.dom.properties.css2.CSS2FontProperties;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.core.impl.engine.RegistryCSSElementProvider;
import org.eclipse.e4.ui.css.core.impl.engine.RegistryCSSPropertyHandlerProvider;
import org.eclipse.e4.ui.css.swt.engine.CSSSWTEngineImpl;
import org.eclipse.e4.ui.css.swt.properties.converters.CSSValueSWTFontConverterImpl;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.widgets.Display;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;

/**
 * Two differences from the Eclipse one. The registry is our own: the default one can be set once in a program,
 * so another engine would not get along with this. And "px" in font-size are pixels, Eclipse takes them for points.
 */
class StandaloneCssEngine extends CSSSWTEngineImpl {

    private static final float POINTS_IN_INCH = 72f;

    StandaloneCssEngine(Display display) {
        super(display);
        registerCSSValueConverter(new FontConverter());
    }

    @Override
    protected void initializeCSSPropertyHandlers() {
        propertyHandlerProviders.add(new RegistryCSSPropertyHandlerProvider(SwtStandaloneCss.getRegistry()));
    }

    @Override
    protected void initializeCSSElementProvider() {
        setElementProvider(new RegistryCSSElementProvider(SwtStandaloneCss.getRegistry()));
    }

    /** The height in {@link FontData} is a fraction, setHeight() would round it. */
    static FontData toPixels(FontData data, CSSPrimitiveValue size, Display display) {
        if (size != null && size.getCssText().endsWith("px")) {
            data.height = size.getFloatValue(CSSPrimitiveValue.CSS_PX) * POINTS_IN_INCH / display.getDPI().y;
        }

        return data;
    }

    private class FontConverter extends CSSValueSWTFontConverterImpl {

        @Override
        public Object convert(CSSValue value, CSSEngine engine, Object context) throws Exception {
            FontData data = (FontData) engine.convert(value, FontData.class, context);
            if (data == null) {
                return null;
            }
            CSSPrimitiveValue size = value instanceof CSS2FontProperties ? ((CSS2FontProperties) value).getSize() : null;

            return new Font(display, toPixels(data, size, display));
        }
    }
}
