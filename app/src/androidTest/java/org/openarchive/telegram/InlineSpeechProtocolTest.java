package org.openarchive.telegram;

import android.content.*;
import android.net.Uri;
import android.os.*;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Exercise the real private :speech service protocol, without downloads or private audio. */
public final class InlineSpeechProtocolTest {
    private final Context target=InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test public void acceptsBeforeReturningCachedTextAndRejectsInvalidRequest()throws Exception{
        String key=TranscriptStore.identity("qa268",UUID.randomUUID().toString());
        String expected="QA268 синтетическая расшифровка";
        try(TranscriptStore store=new TranscriptStore(target)){
            store.put(key,new TranscriptStore.Entry(expected,"base","ru",true));
        }
        BlockingQueue<Message> responses=new LinkedBlockingQueue<>();
        Messenger reply=new Messenger(new Handler(Looper.getMainLooper(),msg->{
            responses.add(Message.obtain(msg));return true;
        }));
        CountDownLatch bound=new CountDownLatch(1);
        Messenger[] remote={null};
        ServiceConnection connection=new ServiceConnection(){
            @Override public void onServiceConnected(ComponentName name,IBinder binder){
                remote[0]=new Messenger(binder);bound.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name){}
        };
        boolean registered=false;
        try{
            registered=target.bindService(new Intent(target,InlineSpeechService.class),connection,Context.BIND_AUTO_CREATE);
            assertTrue("Service binding must succeed",registered);
            assertTrue("Service must connect",bound.await(15,TimeUnit.SECONDS));
            Message invalid=Message.obtain(null,InlineSpeechService.START);
            invalid.replyTo=reply;
            remote[0].send(invalid);
            Message error=responses.poll(10,TimeUnit.SECONDS);
            assertNotNull(error);
            assertEquals(InlineSpeechService.ERROR,error.what);
            error.recycle();

            Message start=Message.obtain(null,InlineSpeechService.START);
            Bundle data=new Bundle();
            data.putString("key",key);
            data.putString("uri",Uri.parse("content://qa268.invalid/unused").toString());
            data.putString("model","base");data.putString("language","ru");
            data.putBoolean("install",false);
            start.setData(data);start.replyTo=reply;
            remote[0].send(start);
            Message ack=responses.poll(10,TimeUnit.SECONDS);
            assertNotNull("Admission acknowledgement required",ack);
            assertEquals(InlineSpeechService.ACCEPTED,ack.what);
            ack.recycle();
            Message done=responses.poll(10,TimeUnit.SECONDS);
            assertNotNull("Cached speech result required",done);
            assertEquals(InlineSpeechService.DONE,done.what);
            assertEquals(expected,done.getData().getString("value"));
            assertTrue(done.getData().getBoolean("corrected"));
            done.recycle();
            assertNull("No duplicate completion",responses.poll(300,TimeUnit.MILLISECONDS));
        }finally{
            if(registered)target.unbindService(connection);
            try(TranscriptStore store=new TranscriptStore(target)){
                store.getWritableDatabase().delete("transcripts","source_key=?",new String[]{key});
            }
        }
    }
}
