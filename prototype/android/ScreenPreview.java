package rw.diamondhouse.preview;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.view.*;
import android.graphics.Color;
import android.content.*;
import android.widget.Toast;
import java.io.*;
import android.util.Base64;

public final class ScreenPreview extends Activity {
    private WebView screen;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int gray=Color.rgb(246,247,250);
        getWindow().setStatusBarColor(gray);
        getWindow().setNavigationBarColor(gray);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        screen=new WebView(this);
        screen.setBackgroundColor(gray);
        setContentView(screen);
        WebSettings s=screen.getSettings();
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(true);
        s.setJavaScriptEnabled(true);
        screen.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){return true;}
        });
        screen.addJavascriptInterface(new Object(){
            @JavascriptInterface public void copy(String text){
                runOnUiThread(()->((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Demo",text)));
            }
        },"DemoAndroid");
        try(InputStream input=getAssets().open("index.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192]; int n;
            while((n=input.read(b))!=-1)out.write(b,0,n);
            screen.loadData(Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP),"text/html","base64");
        }catch(IOException e){throw new IllegalStateException(e);}
        Toast.makeText(this,"Diamond House preview · Sample data only",Toast.LENGTH_LONG).show();
    }
    @Override public void onBackPressed(){
        screen.evaluateJavascript("window.backPreview ? backPreview() : false",r->{if(!"true".equals(r))finish();});
    }
    @Override public void onDestroy(){screen.destroy();super.onDestroy();}
}
