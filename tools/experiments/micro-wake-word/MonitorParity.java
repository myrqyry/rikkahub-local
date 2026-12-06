import me.rerere.asr.providers.MicroVadMonitor;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

public class MonitorParity {
    public static void main(String[] args) throws Exception {
        byte[] pcm=Files.readAllBytes(Path.of(args[1]));
        short[] samples=new short[pcm.length/2];
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        byte[] scores=Files.readAllBytes(Path.of(args[2]));
        int offset=0,blocks=0;
        try (var input=Files.newInputStream(Path.of(args[0])); var monitor=MicroVadMonitor.Companion.open(input)) {
            for(int i=0;i<samples.length;i+=4800) {
                int n=Math.min(4800,samples.length-i);
                if(n!=4800)throw new AssertionError("expected full blocks");
                int end=offset+(i==0?9:10);
                int sum=0;
                for(int k=end-5;k<end;k++)sum+=scores[k]&255;
                Integer actual=monitor.observe(Arrays.copyOfRange(samples,i,i+n));
                if(actual==null||actual!=sum/5||monitor.getWarning()!=null)
                    throw new AssertionError("monitor score block "+blocks+" "+actual+" expected "+sum/5);
                offset=end;
                blocks++;
            }
            monitor.close();
            if(monitor.observe(new short[4800])!=null)throw new AssertionError("closed monitor");
        }
        if(offset!=scores.length)throw new AssertionError("reference length");
        System.out.println("MONITOR_PARITY_PASS blocks="+blocks+" reference_scores="+offset);
    }
}
