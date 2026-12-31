package com.ditz.vkm.ui;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertTrue;

public class ThemeContrastTest {
    @Test
    public void textRemainsReadableOnBothThemes() throws Exception {
        Map<String, String> colors = new HashMap<>();
        NodeList entries = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("src/main/res/values/colors.xml")).getElementsByTagName("color");
        for (int i = 0; i < entries.getLength(); i++) {
            Element color = (Element) entries.item(i);
            colors.put("@color/" + color.getAttribute("name"), color.getTextContent().trim());
        }
        NodeList styles = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("src/main/res/values/themes.xml")).getElementsByTagName("style");
        for (int i = 0; i < styles.getLength(); i++) {
            Element style = (Element) styles.item(i);
            Map<String, String> attrs = new HashMap<>();
            NodeList items = style.getElementsByTagName("item");
            for (int j = 0; j < items.getLength(); j++) {
                Element item = (Element) items.item(j);
                attrs.put(item.getAttribute("name"), colors.get(item.getTextContent().trim()));
            }
            for (String foreground : new String[]{"vkm_text", "vkm_text2", "vkm_accent",
                    "vkm_ok", "vkm_warn", "vkm_err"}) {
                for (String background : new String[]{"vkm_bg", "vkm_surface", "vkm_surface2"}) {
                    assertReadable(style.getAttribute("name") + " " + foreground + "/" + background,
                            attrs.get(foreground), attrs.get(background));
                }
            }
            assertReadable(style.getAttribute("name") + " primary button",
                    attrs.get("colorOnPrimary"), attrs.get("colorPrimary"));
        }
    }

    private static void assertReadable(String label, String foreground, String background) {
        double a = luminance(foreground);
        double b = luminance(background);
        double ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        assertTrue(label + " contrast " + ratio + " < 4.5", ratio >= 4.5);
    }

    private static double luminance(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        double result = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) {
            double channel = ((rgb >> (16 - i * 8)) & 255) / 255.0;
            double linear = channel <= 0.04045 ? channel / 12.92
                    : Math.pow((channel + 0.055) / 1.055, 2.4);
            result += linear * weights[i];
        }
        return result;
    }
}
