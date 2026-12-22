import java.nio.file.*;
import java.util.*;
public class ExternalSortTest {
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sort-test");
        try{
            Path in=dir.resolve("in.txt"),out=dir.resolve("out.txt");
            var values=new ArrayList<String>(List.of("","z","a","a","é","A"));
            var rng=new Random(17);
            for(int i=0;i<1000;i++)values.add("row-"+rng.nextInt(500));
            Files.write(in,values);
            var expected=values.stream().sorted().toList();
            var stats=ExternalSort.sort(in,out,13,3);
            if(!Files.readAllLines(out).equals(expected)||stats.mergePasses()<2||stats.lines()!=values.size())throw new AssertionError();
            ExternalSort.sort(in,in,100,2);
            if(!Files.readAllLines(in).equals(expected))throw new AssertionError("in-place sort");
            Files.writeString(in,"");ExternalSort.sort(in,out,1,2);
            if(Files.size(out)!=0)throw new AssertionError("empty input");
            System.out.println("ExternalSortTest OK; "+stats);
        }finally{
            try(var files=Files.list(dir)){for(Path p:files.toList())Files.deleteIfExists(p);}
            Files.deleteIfExists(dir);
        }
    }
}
