import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** External merge sort for UTF-8 text, ordered by Java String.compareTo. */
public final class ExternalSort {
    private record Head(String line,int reader) {}
    public record Stats(long lines,int initialRuns,int mergePasses) {}
    public static Stats sort(Path input,Path output,int linesPerRun,int fanIn) throws IOException {
        if(linesPerRun<1||fanIn<2||fanIn>1024)throw new IllegalArgumentException("run >= 1 and fan-in between 2 and 1024");
        Path target=output.toAbsolutePath();
        Path work=Files.createTempDirectory(target.getParent(),".sort-");
        try {
            var runs=new ArrayList<Path>();
            long count=0;
            try(var reader=Files.newBufferedReader(input,StandardCharsets.UTF_8)){
                var buffer=new ArrayList<String>();
                String line;
                while((line=reader.readLine())!=null){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Sort interrupted");
                    buffer.add(line);count=Math.incrementExact(count);
                    if(buffer.size()==linesPerRun){runs.add(writeRun(buffer,work));buffer.clear();}
                }
                if(!buffer.isEmpty())runs.add(writeRun(buffer,work));
            }
            int initial=runs.size(),passes=0;
            if(runs.isEmpty())runs.add(Files.createTempFile(work,"empty",".txt"));
            while(runs.size()>1){
                var next=new ArrayList<Path>();
                for(int start=0;start<runs.size();start+=fanIn){
                    var group=runs.subList(start,Math.min(start+fanIn,runs.size()));
                    if(group.size()==1){next.add(group.get(0));continue;}
                    Path merged=Files.createTempFile(work,"merge",".txt");
                    merge(group,merged);
                    next.add(merged);
                    for(Path path:group)Files.delete(path);
                }
                runs=next;passes++;
            }
            // Staging in the destination directory allows same-filesystem atomic replacement.
            Files.move(runs.get(0),target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            return new Stats(count,initial,passes);
        } finally {
            try(var files=Files.list(work)){
                for(Path path:files.toList())Files.deleteIfExists(path);
            }
            Files.deleteIfExists(work);
        }
    }
    private static Path writeRun(List<String> buffer,Path work)throws IOException{
        buffer.sort(String::compareTo);
        Path run=Files.createTempFile(work,"run",".txt");
        Files.write(run,buffer,StandardCharsets.UTF_8);
        return run;
    }
    private static void merge(List<Path> runs,Path output)throws IOException{
        var readers=new ArrayList<BufferedReader>();
        var heap=new PriorityQueue<>(Comparator.comparing(Head::line).thenComparingInt(Head::reader));
        try(var writer=Files.newBufferedWriter(output,StandardCharsets.UTF_8)){
            for(Path run:runs){
                var rd=Files.newBufferedReader(run,StandardCharsets.UTF_8);
                readers.add(rd);
                String first=rd.readLine();
                if(first!=null)heap.add(new Head(first,readers.size()-1));
            }
            while(!heap.isEmpty()){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Sort interrupted");
                Head head=heap.remove();writer.write(head.line());writer.newLine();
                String next=readers.get(head.reader()).readLine();
                if(next!=null)heap.add(new Head(next,head.reader()));
            }
        }finally{
            IOException failure=null;
            for(var reader:readers)try{reader.close();}catch(IOException e){if(failure==null)failure=e;else failure.addSuppressed(e);}
            if(failure!=null)throw failure;
        }
    }
    public static void main(String[] args)throws IOException{
        if(args.length!=4){System.err.println("Usage: ExternalSort <input> <output> <lines-per-run> <fan-in>");return;}
        System.out.println(sort(Path.of(args[0]),Path.of(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3])));
    }
}
