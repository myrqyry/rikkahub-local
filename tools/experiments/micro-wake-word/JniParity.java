import me.rerere.asr.providers.MicroVadNative;
import java.nio.*;
import java.nio.file.*;
import java.io.*;

public class JniParity {
    public static void main(String[] args) throws Exception {
        byte[] model=Files.readAllBytes(Path.of(args[0]));
        byte[] pcm=Files.readAllBytes(Path.of(args[1]));
        short[] samples=new short[pcm.length/2];
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        byte[] expected=Files.readAllBytes(Path.of(args[2]));
        try (MicroVadNative a=new MicroVadNative(model); MicroVadNative b=new MicroVadNative(model)) {
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            for(int i=0;i<samples.length;i+=257){
                out.write(a.feed(java.util.Arrays.copyOfRange(samples,i,Math.min(i+257,samples.length))));
            }
            if(!java.util.Arrays.equals(out.toByteArray(),expected))throw new AssertionError("score parity");
            if(b.feed(new short[0]).length!=0)throw new AssertionError("empty input");
            try {b.feed(new short[16001]);throw new AssertionError("oversized input");}
            catch(IllegalArgumentException ok){}
            ByteArrayOutputStream second=new ByteArrayOutputStream();
            for(int i=0;i<samples.length;i+=16000) {
                second.write(b.feed(java.util.Arrays.copyOfRange(samples,i,Math.min(i+16000,samples.length))));
            }
            if(!java.util.Arrays.equals(second.toByteArray(),expected))
                throw new AssertionError("independent state or block size parity");
            a.close();
            try {a.feed(new short[1]);throw new AssertionError("closed");}
            catch(IllegalStateException ok){}
        }
        model[0]^=1;
        try {new MicroVadNative(model);throw new AssertionError("hash");}
        catch(IllegalArgumentException ok){}
        System.out.println("JNI_PARITY_PASS "+expected.length);
    }
}
