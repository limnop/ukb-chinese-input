package juloo.keyboard2;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.*;
import static org.junit.Assert.*;

public class OfflineInputTest
{
  private static Document read(String path) throws Exception
  {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(path));
  }

  @Test public void noNetworkOrBootReceiverPermission() throws Exception
  {
    Document manifest = read("AndroidManifest.xml");
    NodeList permissions = manifest.getElementsByTagName("uses-permission");
    for (int i = 0; i < permissions.getLength(); i++)
    {
      String name = ((Element)permissions.item(i)).getAttribute("android:name");
      assertNotEquals("android.permission.INTERNET", name);
      assertNotEquals("android.permission.RECEIVE_BOOT_COMPLETED", name);
    }
    Element service = (Element)manifest.getElementsByTagName("service").item(0);
    assertEquals("true", service.getAttribute("android:directBootAware"));
  }

  @Test public void languageLayoutsHaveNoExternalDictionaryDependency() throws Exception
  {
    NodeList subtypes = read("res/xml/method.xml").getElementsByTagName("subtype");
    assertTrue(subtypes.getLength() >= 113);
    for (int i = 0; i < subtypes.getLength(); i++)
    {
      String extra = ((Element)subtypes.item(i)).getAttribute("android:imeSubtypeExtraValue");
      assertTrue(extra.contains("default_layout="));
      assertFalse(extra.contains("dictionary="));
    }
    assertFalse(new File("assets/zh.dict").exists());
  }
}
