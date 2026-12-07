/*
 * The two shipped files, read as XML. Why: the one with the logger cannot run here (this build has
 * no tenavu-logger), so what an application relies on is compared with the one that does.
 */
package com.tenavu.errors;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class ShippedHandlersTest {

  private static Document read(String file) throws Exception {
    try (InputStream in = ShippedHandlersTest.class.getResourceAsStream("/tenavu/" + file)) {
      return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in);
    }
  }

  /** Every element in document order, as "tag name/variableName". */
  private static List<String> elements(Document document, String tag) {
    NodeList nodes = document.getElementsByTagName(tag);
    List<String> found = new ArrayList<>();
    for (int i = 0; i < nodes.getLength(); i++) {
      Element element = (Element) nodes.item(i);
      found.add(element.getTagName() + " " + element.getAttribute("name") + element.getAttribute("variableName")
          + " " + element.getAttribute("value"));
    }
    return found;
  }

  @Test
  @DisplayName("Same global names and variables, no configuration, the flag and the guarded call")
  void sameAsTheHandlerWithoutLogger() throws Exception {
    Document plain = read("errors.xml");
    Document logger = read("errors-with-logger.xml");
    for (String tag : List.of("on-error-propagate", "error-handler", "set-variable", "remove-variable")) {
      List<String> expected = elements(plain, tag);
      List<String> actual = elements(logger, tag);
      // The one error-handler more is the try's, which has no name.
      actual.remove("error-handler  ");
      assertEquals(expected, actual, tag);
    }
    assertEquals(0, logger.getElementsByTagName("configuration").getLength());
    // Without it the runtime logs a block with the error's text.
    for (String tag : List.of("on-error-propagate", "on-error-continue")) {
      assertEquals("false", ((Element) logger.getElementsByTagName(tag).item(0)).getAttribute("logException"), tag);
    }
    Element config = (Element) logger.getElementsByTagName("tenavu-errors:config").item(0);
    assertEquals("tenavu-errors-config", config.getAttribute("name"));
    assertEquals("true", config.getAttribute("loggerWritesEvent"));
    Element call = (Element) logger.getElementsByTagName("tenavu-logger:log").item(0);
    assertEquals("try", call.getParentNode().getNodeName());
    assertEquals("when", call.getParentNode().getParentNode().getNodeName());
    assertEquals("#[vars.tenavuErrorResult.firstHandling]",
        ((Element) call.getParentNode().getParentNode()).getAttribute("expression"));
  }
}
