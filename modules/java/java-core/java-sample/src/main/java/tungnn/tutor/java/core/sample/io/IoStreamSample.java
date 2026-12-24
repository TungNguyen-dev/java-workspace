package tungnn.tutor.java.core.sample.io;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;

public class IoStreamSample {

    static void main() throws IOException {
        Path directory = Files.createTempDirectory("io-stream-sample");
        Path inPath = directory.resolve("input.txt");
        Path outPath = directory.resolve("output.txt");
        try {
            Files.writeString(inPath, "first line\nsecond line\n");

            byteStream(inPath, outPath);
            printOutput(outPath);
            characterStreams(inPath, outPath);
            printOutput(outPath);
            characterStreamBasedOnByteStream(inPath, outPath);
            printOutput(outPath);
            bufferedByteStream(inPath, outPath);
            printOutput(outPath);
            bufferedCharacterStream(inPath, outPath);
            printOutput(outPath);
            lineOrientedIO(inPath, outPath);
            printOutput(outPath);
            flushingBufferedStream(outPath);
            printOutput(outPath);
        } finally {
            Files.deleteIfExists(inPath);
            Files.deleteIfExists(outPath);
            Files.delete(directory);
        }
    }

    private static void printOutput(Path outPath) throws IOException {
        System.out.println();
        System.out.println("Output file: " + Files.readString(outPath));
    }

    public static void byteStream(Path inPath, Path outPath) throws IOException {
        try (InputStream in = Files.newInputStream(inPath)) {
            int b;
            while ((b = in.read()) != -1) {
                System.out.print(b + " ");
            }
        }

        try (OutputStream out = Files.newOutputStream(outPath)) {
            byte[] data = {72, 101, 108, 108, 111, 44, 32, 87, 111, 114, 108, 100, 33};
            for (byte b : data) {
                out.write(b);
            }
        }
    }

    public static void characterStreams(Path inPath, Path outPath) throws IOException {
        try (Reader reader = new FileReader(inPath.toFile())) {
            int c;
            while ((c = reader.read()) != -1) {
                System.out.print((char) c);
            }
        }

        try (Writer writer = new FileWriter(outPath.toFile())) {
            char[] chars = {'H', 'e', 'l', 'l', 'o'};
            for (char c : chars) {
                writer.write(c);
            }
        }
    }

    public static void characterStreamBasedOnByteStream(Path inPath, Path outPath) throws IOException {
        try (Reader reader = new InputStreamReader(Files.newInputStream(inPath))) {
            int c;
            while ((c = reader.read()) != -1) {
                System.out.print((char) c);
            }
        }

        try (Writer writer = new OutputStreamWriter(Files.newOutputStream(outPath))) {
            char[] chars = {'H', 'e', 'l', 'l', 'o'};
            for (char c : chars) {
                writer.write(c);
            }
        }
    }

    public static void bufferedByteStream(Path inPath, Path outPath) throws IOException {
        try (InputStream in = Files.newInputStream(inPath);
                BufferedInputStream buffIn = new BufferedInputStream(in)) {
            int b;
            while ((b = buffIn.read()) != -1) {
                System.out.print(b + " ");
            }
        }

        try (OutputStream out = Files.newOutputStream(outPath);
                BufferedOutputStream buffOut = new BufferedOutputStream(out)) {
            byte[] data = {72, 101, 108, 108, 111, 44, 32, 87, 111, 114, 108, 100, 33};
            for (byte b : data) {
                buffOut.write(b);
            }
        }
    }

    public static void bufferedCharacterStream(Path inPath, Path outPath) throws IOException {
        try (FileReader fileReader = new FileReader(inPath.toFile());
                BufferedReader bufferedReader = new BufferedReader(fileReader)) {
            int c;
            while ((c = bufferedReader.read()) != -1) {
                System.out.print((char) c);
            }
        }

        try (FileWriter fileWriter = new FileWriter(outPath.toFile());
                BufferedWriter bufferedWriter = new BufferedWriter(fileWriter)) {
            char[] chars = {'H', 'e', 'l', 'l', 'o'};
            for (char c : chars) {
                bufferedWriter.write(c);
            }
        }
    }

    public static void lineOrientedIO(Path inPath, Path outPath) throws IOException {
        try (BufferedReader bufferedReader = Files.newBufferedReader(inPath)) {
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                System.out.println(line);
            }
        }

        try (BufferedWriter bufferedWriter = Files.newBufferedWriter(outPath)) {
            String line = "Hello, World!";
            bufferedWriter.write(line);
        }
    }

    static void flushingBufferedStream(Path outPath) throws IOException {
        try (BufferedWriter bufferedWriter = Files.newBufferedWriter(outPath)) {
            String line = "Hello, World!";
            bufferedWriter.write(line);
            bufferedWriter.flush();
        }
    }
}
