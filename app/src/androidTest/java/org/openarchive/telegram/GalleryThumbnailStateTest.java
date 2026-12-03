package org.openarchive.telegram;

import android.app.Instrumentation;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import java.io.*;
import java.lang.reflect.*;
import java.util.UUID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Actual local decoder and asynchronous UI state; no personal media. */
@RunWith(AndroidJUnit4.class)
public final class GalleryThumbnailStateTest {
    @Rule public ActivityTestRule<MainActivity> rule=new ActivityTestRule<>(MainActivity.class);
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private static Field field(String name)throws Exception{
        Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private void request(MainActivity a,ImageView image,TextView label,String path)throws Exception{
        inst.runOnMainSync(()->{
            try{
                image.setImageDrawable(null);label.setText("…");label.setTextSize(12);label.setTag(false);
                label.setVisibility(View.VISIBLE);
                image.setTag(R.id.ta_gallery_preview_label,label);
                Method m=MainActivity.class.getDeclaredMethod("loadThumbnail",String.class,String.class,ImageView.class);
                m.setAccessible(true);m.invoke(a,path,"image",image);
            }catch(Exception e){throw new AssertionError(e);}
        });
    }
    private void await(ImageView image,TextView label,boolean available)throws Exception{
        long deadline=android.os.SystemClock.uptimeMillis()+10000;
        while(android.os.SystemClock.uptimeMillis()<deadline){
            boolean[] ready={false};
            inst.runOnMainSync(()->{
                String expected=available?"Предпросмотр готов":"Предпросмотр недоступен";
                CharSequence desc=((View)image.getParent()).getContentDescription();
                boolean accessible=desc!=null&&desc.toString().startsWith("QA tile · ")&&desc.toString().contains(expected);
                ready[0]=accessible&&(available?image.getDrawable()!=null&&label.getVisibility()==View.GONE:
                    image.getDrawable()==null&&label.getVisibility()==View.VISIBLE&&"Нет превью".contentEquals(label.getText()));
            });
            if(ready[0])return;
            android.os.SystemClock.sleep(50);
        }
        fail("Preview state did not settle: available="+available);
    }
    @Test public void actualAndMissingPhotoNeverShareRecycledPreviewState()throws Exception{
        MainActivity a=rule.getActivity();
        File dir=new File(a.getCacheDir(),"gallery-preview-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        try(InputStream in=inst.getContext().getAssets().open("photo.png");
            OutputStream out=new FileOutputStream(new File(dir,"real.png"))){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
        Object oldFolder=field("folder").get(a),oldKey=field("activeKey").get(a);
        ImageView[] image=new ImageView[1];TextView[] label=new TextView[1];
        try{
            inst.runOnMainSync(()->{
                try{
                    field("folder").set(a,new DocumentFolder(a.getContentResolver(),dir));
                    field("activeKey").set(a,"gallery-"+UUID.randomUUID());
                    image[0]=new ImageView(a);label[0]=new TextView(a);
                    android.widget.FrameLayout tile=new android.widget.FrameLayout(a);
                    tile.setTag("QA tile");tile.addView(image[0]);tile.addView(label[0]);
                }catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"missing.png");await(image[0],label[0],false);
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            request(a,image[0],label[0],"missing.png");await(image[0],label[0],false);
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            File empty=new File(dir,"empty");
            assertTrue(empty.mkdirs());
            inst.runOnMainSync(()->{
                try{field("folder").set(a,new DocumentFolder(a.getContentResolver(),empty));}
                catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],false);
            inst.runOnMainSync(()->{
                try{field("folder").set(a,new DocumentFolder(a.getContentResolver(),dir));}
                catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],true);
            inst.runOnMainSync(()->{
                try{field("folder").set(a,null);}catch(Exception e){throw new AssertionError(e);}
            });
            request(a,image[0],label[0],"real.png");await(image[0],label[0],false);
        }finally{
            inst.runOnMainSync(()->{
                try{field("folder").set(a,oldFolder);field("activeKey").set(a,oldKey);}
                catch(Exception e){throw new AssertionError(e);}
            });
            ArchiveFileImport.deleteTree(dir);
        }
    }

    @Test public void inlinePhotoHasCompactMissingStateAndRealDecoderClearsIt()throws Exception{
        MainActivity a=rule.getActivity();
        File dir=new File(a.getCacheDir(),"inline-preview-"+UUID.randomUUID());
        assertTrue(dir.mkdirs());
        try(InputStream in=inst.getContext().getAssets().open("photo.png");
            OutputStream out=new FileOutputStream(new File(dir,"real.png"))){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
        Object oldFolder=field("folder").get(a),oldKey=field("activeKey").get(a);
        android.widget.FrameLayout[] box=new android.widget.FrameLayout[1];
        try{
            inst.runOnMainSync(()->{
                try{
                    field("folder").set(a,null);
                    field("activeKey").set(a,"inline-"+UUID.randomUUID());
                    MessageDb.Attachment item=new MessageDb.Attachment();item.kind="image";item.path="real.png";
                    Method tile=MainActivity.class.getDeclaredMethod("mediaTile",MessageDb.Attachment.class,boolean.class);
                    tile.setAccessible(true);
                    android.widget.FrameLayout outer=(android.widget.FrameLayout)tile.invoke(a,item,false);
                    android.widget.FrameLayout missing=(android.widget.FrameLayout)outer.getChildAt(0);
                    ImageView image=(ImageView)missing.getChildAt(0);
                    TextView status=(TextView)image.getTag(R.id.ta_gallery_preview_label);
                    assertEquals(View.VISIBLE,status.getVisibility());
                    assertEquals("Нет предпросмотра · открыть файл",status.getText().toString());
                    assertTrue(missing.getContentDescription().toString().contains("Предпросмотр недоступен"));
                    assertTrue(missing.isClickable());
                    assertTrue(missing.getLayoutParams().height<=Math.round(104*a.getResources().getDisplayMetrics().density));
                    field("folder").set(a,new DocumentFolder(a.getContentResolver(),dir));
                    outer=(android.widget.FrameLayout)tile.invoke(a,item,false);
                    box[0]=(android.widget.FrameLayout)outer.getChildAt(0);
                }catch(Exception e){throw new AssertionError(e);}
            });
            long deadline=android.os.SystemClock.uptimeMillis()+10000;
            boolean[] ready={false};
            while(android.os.SystemClock.uptimeMillis()<deadline&&!ready[0]){
                inst.runOnMainSync(()->{
                    ImageView image=(ImageView)box[0].getChildAt(0);
                    TextView status=(TextView)image.getTag(R.id.ta_gallery_preview_label);
                    ready[0]=image.getDrawable()!=null&&status.getVisibility()==View.GONE&&
                        box[0].getContentDescription().toString().contains("Предпросмотр готов");
                });
                if(!ready[0])android.os.SystemClock.sleep(50);
            }
            assertTrue("Real decoded photo must replace loading state",ready[0]);
        }finally{
            inst.runOnMainSync(()->{try{field("folder").set(a,oldFolder);field("activeKey").set(a,oldKey);}
                catch(Exception e){throw new AssertionError(e);}});
            ArchiveFileImport.deleteTree(dir);
        }
    }

    @Test @SuppressWarnings({"rawtypes","unchecked"})
    public void mediaListKeepsMetadataAndSelectionToolbarInPlace()throws Exception{
        MainActivity a=rule.getActivity();
        inst.runOnMainSync(()->{
            android.content.SharedPreferences prefs=a.getPreferences(android.content.Context.MODE_PRIVATE);
            boolean hadGrid=prefs.contains("gallery_grid_video");
            boolean oldGrid=prefs.getBoolean("gallery_grid_video",true);
            try{
                Object oldScreen=field("screen").get(a),oldKind=field("mediaKind").get(a);
                Object oldFolder=field("folder").get(a),oldMulti=field("multiSelectMedia").get(a);
                Object oldArchive=field("selectedMediaArchive").get(a);
                java.util.Map selection=(java.util.Map)field("mediaSelection").get(a);
                java.util.Map saved=new java.util.LinkedHashMap(selection);
                Method bars=MainActivity.class.getDeclaredMethod("configureBars");bars.setAccessible(true);
                try{
                    field("screen").set(a,"media");field("mediaKind").set(a,"video");
                    field("folder").set(a,null);field("multiSelectMedia").set(a,true);
                    field("selectedMediaArchive").set(a,field("activeKey").get(a));selection.clear();
                    prefs.edit().putBoolean("gallery_grid_video",false).commit();
                    bars.invoke(a);
                    android.widget.Button save=(android.widget.Button)field("mediaSelectionSave").get(a);
                    android.widget.Button album=(android.widget.Button)field("mediaSelectionAlbum").get(a);
                    android.widget.LinearLayout bar=(android.widget.LinearLayout)field("filterBar").get(a);
                    View filter=bar.getChildAt(0);
                    assertFalse(save.isEnabled());assertFalse(album.isEnabled());
                    Class<?> type=Class.forName("org.openarchive.telegram.MainActivity$MediaGalleryAdapter");
                    Constructor<?> constructor=type.getDeclaredConstructor(MainActivity.class);
                    constructor.setAccessible(true);
                    androidx.recyclerview.widget.RecyclerView.Adapter adapter=
                        (androidx.recyclerview.widget.RecyclerView.Adapter)constructor.newInstance(a);
                    MessageDb.Attachment item=new MessageDb.Attachment();
                    item.id=123;item.messageId=1;item.kind="video";item.date="2026-03-01 10:00:00";
                    item.path="video/very-long-recording-name-for-a-narrow-screen.mp4";
                    Method append=type.getDeclaredMethod("append",java.util.List.class);append.setAccessible(true);
                    append.invoke(adapter,java.util.Collections.singletonList(item));
                    androidx.recyclerview.widget.RecyclerView parent=
                        (androidx.recyclerview.widget.RecyclerView)field("mediaRecycler").get(a);
                    androidx.recyclerview.widget.RecyclerView.ViewHolder holder=adapter.onCreateViewHolder(parent,1);
                    adapter.onBindViewHolder(holder,1);
                    Field titleField=holder.getClass().getDeclaredField("listTitle");titleField.setAccessible(true);
                    Field metaField=holder.getClass().getDeclaredField("listMeta");metaField.setAccessible(true);
                    TextView title=(TextView)titleField.get(holder),meta=(TextView)metaField.get(holder);
                    assertEquals("very-long-recording-name-for-a-narrow-screen.mp4",title.getText().toString());
                    assertEquals("Видео · 2026-03-01",meta.getText().toString());
                    assertTrue(holder.itemView.getContentDescription().toString().contains("Не выбран"));
                    holder.itemView.performClick();
                    assertTrue(holder.itemView.isSelected());
                    assertTrue(save.isEnabled());assertTrue(album.isEnabled());
                    assertTrue(save.getText().toString().endsWith("1"));
                    assertSame("Selection must not recreate filters",filter,bar.getChildAt(0));
                    assertSame(save,field("mediaSelectionSave").get(a));
                    assertTrue(holder.itemView.getContentDescription().toString().contains("Выбран"));
                    holder.itemView.performClick();
                    assertFalse(holder.itemView.isSelected());assertFalse(save.isEnabled());
                    assertFalse(album.isEnabled());assertSame(filter,bar.getChildAt(0));
                }finally{
                    field("screen").set(a,oldScreen);field("mediaKind").set(a,oldKind);
                    field("folder").set(a,oldFolder);field("multiSelectMedia").set(a,oldMulti);
                    field("selectedMediaArchive").set(a,oldArchive);
                    selection.clear();selection.putAll(saved);
                    if(hadGrid)prefs.edit().putBoolean("gallery_grid_video",oldGrid).commit();
                    else prefs.edit().remove("gallery_grid_video").commit();
                    bars.invoke(a);
                }
            }catch(Exception e){throw new AssertionError(e);}
        });
    }
}
