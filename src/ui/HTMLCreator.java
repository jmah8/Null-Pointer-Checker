package ui;



import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.TokenStream;
import parser.JavaLexer;
import parser.JavaParser;
import parser.ParseToAST;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Array;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HTMLCreator {
    public static void main(String[] args) throws IOException {
        JavaLexer lexer = new JavaLexer(CharStreams.fromFileName("input.txt"));
        lexer.reset();
        TokenStream tokens = new CommonTokenStream(lexer);
        System.out.println("Done tokenizing");

        JavaParser parser = new JavaParser(tokens);
        System.out.println("Done parsing");

        ParseToAST visitor = new ParseToAST();
        System.out.println("Done visiting");
        visitor.visitCompilationUnit((parser.compilationUnit()));
        HashMap<Integer, String> errorLog = visitor.getLineToErrorMap();

        // Mock data
//        Integer[] keys = new Integer[]{5,11,22};
//        String[] values = new String[]{"first","second","third"};
//        Map<Integer,String> errorLog = new HashMap<>();
//        for (int i = 0; i < keys.length; i++) {
//            errorLog.put(keys[i], values[i]);
//        }

        // For reading line by line
        File codeFile = new File("input.txt");
        FileReader fr = new FileReader(codeFile);
        BufferedReader br = new BufferedReader(fr);
        List<String> code = new ArrayList<>();
        String line = br.readLine();
        int lineNum = 1;
        while(line != null)
        {
            code.add(lineNum + ".   " + line);
            line = br.readLine();
            lineNum++;
        }
        fr.close();

        // Adding styling + error message to line
        for (Map.Entry<Integer, String> entry : errorLog.entrySet()) {
            StringBuilder codeText = new StringBuilder(code.get(entry.getKey()));
            codeText.insert(0, "<span class=error>");
            codeText.append("        <b>// " + entry.getValue() + "</b></span>");
            code.set(entry.getKey(), codeText.toString());
        }

        // Debugging print
        System.out.println("Contents of File: ");
        for (int i = 0; i < code.size(); i++) {
            System.out.println(code.get(i));
        }

        // Writing to file
        StringBuilder codeWithError = new StringBuilder();
        for (int i = 0; i < code.size(); i++) {
            codeWithError.append(code.get(i));
            codeWithError.append("\n");
        }
        String template = Files.readString(Path.of("template.html"));
        String output = template.replace("$fileName", "File Name Here");
        output = output.replace("$code", codeWithError);
        File newHtmlFile = new File("output.html");
        FileWriter fw = new FileWriter(newHtmlFile);
        fw.write(output);
        fw.close();
        newHtmlFile.createNewFile();



    // For reading whole file
//        String template = Files.readString(Path.of("template.html"));
//        String code = Files.readString(Path.of("input.txt"));
//        String output = template.replace("$code", code);
//        System.out.println(output);
//        File newHtmlFile = new File("test.html");
//        FileWriter fw = new FileWriter(newHtmlFile);
//        fw.write(output);
//        fw.close();
//        newHtmlFile.createNewFile();
    }
}
