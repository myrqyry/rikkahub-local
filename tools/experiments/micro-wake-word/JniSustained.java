import me.rerere.asr.providers.MicroVadNative;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

public class JniSustained {
    public static void main(String[] args) throws Exception {
        byte[] model=Files.readAllBytes(Path.of(args[0]));
        byte[] pcm=Files.readAllBytes(Path.of(args[1]));
        short[] samples=new short[pcm.length/2];
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        if(samples.length!=48000)throw new AssertionError("expected three-second fixture");
        short[][] chunks=new short[10][];
        for(int i=0;i<10;i++)chunks[i]=Arrays.copyOfRange(samples,i*4800,(i+1)*4800);
        long[] times=new long[1000];
        long initStart=System.nanoTime();
        try(MicroVadNative v=new MicroVadNative(model)){
            double initMs=(System.nanoTime()-initStart)/1e6;
            int outputs=0;
            for(int i=0;i<10;i++) {
                byte[] scores=v.feed(chunks[i]);
                if(scores.length!=(i==0?9:10))throw new AssertionError("warmup framing");
            }
            long start=System.nanoTime();
            for(int i=0;i<times.length;i++){
                long before=System.nanoTime();
                byte[] scores=v.feed(chunks[i%10]);
                times[i]=System.nanoTime()-before;
                if(scores.length!=10)throw new AssertionError("stream framing");
                outputs+=scores.length;
            }
            double wall=(System.nanoTime()-start)/1e9;
            Arrays.sort(times);
            System.out.printf(Locale.ROOT,"SUSTAINED_PASS outputs=%d input_s=300 wall_s=%.3f realtime=%.1f p50_ms=%.4f p95_ms=%.4f max_ms=%.4f init_ms=%.3f%n",
                outputs,wall,300/wall,times[499]/1e6,times[949]/1e6,times[999]/1e6,initMs);
            for(String line:Files.readAllLines(Path.of("/proc/self/status"))) {
                if(line.startsWith("VmRSS:")||line.startsWith("VmHWM:"))System.out.println(line);
            }
        }
        for(int i=0;i<50;i++)try(MicroVadNative v=new MicroVadNative(model)){
            if(v.feed(chunks[0]).length!=9)throw new AssertionError("recreate framing");
        }
        System.out.println("LIFECYCLE_PASS 50");
    }
}
