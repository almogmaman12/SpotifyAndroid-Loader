import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class InspectPlayerAbiTest {
    @TempDir Path dir;
    private Path archive(String name,String entry,byte[] bytes)throws Exception{
        Path path=dir.resolve(name);
        try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(path))){
            zip.putNextEntry(new ZipEntry(entry));zip.write(bytes);zip.closeEntry();
            zip.putNextEntry(new ZipEntry("other/ignored.apk"));zip.write(new byte[]{9});zip.closeEntry();
        }
        return path;
    }
    @Test void extractsOnlyRootBaseToChosenTemporaryPath()throws Exception{
        byte[] bytes={1,2,3,4};
        Path input=archive("valid.apkm","base.apk",bytes),output=dir.resolve("output.apk");
        InspectPlayerAbi.extractBase(input.toFile(),output,16);
        assertArrayEquals(bytes,Files.readAllBytes(output));
        assertFalse(Files.exists(dir.resolve("other")));
    }
    @Test void rejectsWrongEntryAndOversizedBase()throws Exception{
        Path wrong=archive("wrong.apkm","nested/base.apk",new byte[]{1});
        Path big=archive("big.apkm","base.apk",new byte[]{1,2,3,4});
        assertThrows(java.io.IOException.class,()->InspectPlayerAbi.extractBase(wrong.toFile(),dir.resolve("wrong.apk"),16));
        assertThrows(java.io.IOException.class,()->InspectPlayerAbi.extractBase(big.toFile(),dir.resolve("big.apk"),3));
        assertThrows(java.io.IOException.class,()->InspectPlayerAbi.extractBase(big.toFile(),dir.resolve("big.apk"),0));
    }
}
