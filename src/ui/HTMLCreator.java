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
import java.util.*;

import java.io.IOException;

public class HTMLCreator {
    private static StringBuilder allCodeBlocks = new StringBuilder();
    private static StringBuilder filePane = new StringBuilder();
    private static final String codeBlockTemplate = """
            <div class="code" id="$fileName">
            <h2 class="name">$fileName</h2>
            <pre>
            <code>
            $code
            </code>
            </pre>
            </div>
            """;
    public static void main(String[] args) throws IOException {
        // Get user to input file/directory they want to analyze
        System.out.println("Enter directory/file you want to analyze");
        Scanner scanner = new Scanner(System.in);
        String filePath = scanner.nextLine();

        // Make file pane and make code blocks
        filePane.append("<ul>\n");
        listAllFilesInFolder(new File(filePath));
        filePane.append("<ul>\n");

        // Read template and replace with actual content
        String template = Files.readString(Path.of("template.html"));
        String output = template.replace("$links", filePane.toString());
        output = output.replace("$code", allCodeBlocks.toString());

        // Make output file
        File newHtmlFile = new File("output.html");
        FileWriter fw = new FileWriter(newHtmlFile);
        fw.write(output);
        fw.close();
        newHtmlFile.createNewFile();

        System.out.println("Check output.html for the results");
    }

    private static StringBuilder addErrorMessageToCode(HashMap<Integer, String> lineToErrorMap, String filePath) throws IOException {
        // For reading line by line
        File codeFile = new File(filePath);
        FileReader fr = new FileReader(codeFile);
        BufferedReader br = new BufferedReader(fr);
        List<String> code = new ArrayList<>();
        String line = br.readLine();
        int lineNum = 1;
        while(line != null)
        {
            // Add line number + spacing for each line
            StringBuilder sb = new StringBuilder();
            sb.append(lineNum + ".");
            for (int i = 0; i < 4 - Integer.toString(lineNum).length(); i++) {
                sb.append(" ");
            }
            sb.append(line);

            code.add(sb.toString());
            line = br.readLine();
            lineNum++;
        }
        fr.close();

        // Adding styling + error message to line
        for (Map.Entry<Integer, String> entry : lineToErrorMap.entrySet()) {
            int key = entry.getKey() - 1; // -1 since array 0-based indexing but line count 1-based indexing
            StringBuilder codeText = new StringBuilder(code.get(key));
            codeText.insert(0, "<span class=error>");
            codeText.append("        <b>// " + entry.getValue() + "</b></span>");
            code.set(key, codeText.toString());
        }

        // Writing errors
        StringBuilder codeBlock = new StringBuilder();
        for (int i = 0; i < code.size(); i++) {
            codeBlock.append(code.get(i));
            codeBlock.append("\n");
        }
        return codeBlock;
    }

    public static void listAllFilesInFolder(File folder) throws IOException {
        if (folder.isFile()) {
            runNPECheckerOnFiles(folder);
        } else {
            filePane.append("<li>&#128194 " + folder.getName() + "</li>" + "\n");
            filePane.append("<ul>\n");
            for (File file : folder.listFiles()) {
                if (file.isDirectory()) {
                    listAllFilesInFolder(file);
                } else {
                    runNPECheckerOnFiles(file);
                }
            }
        }
        filePane.append("</ul>\n");
    }

    private static void runNPECheckerOnFiles(File file) throws IOException {
        int idx = file.getName().lastIndexOf(".");
        if (idx > 0 && file.getName().substring(idx + 1).equals("java")) { // Java file
            filePane.append("<li class=clickable-file value=" + file.getName() + " onClick=\"display(this)\"" + ">&#128196 " + file.getName() + "</li>" + "\n");

            // Run NPE checker and add results to UI
            HashMap<Integer, String> lineToErrorMap = runNPChecker(file.getPath());
            String currentCodeBlock = addErrorsToFile(file, lineToErrorMap);
            allCodeBlocks.append(currentCodeBlock);
        } else { // Not java file don't run checker
            filePane.append("<li>&#128195 " + file.getName() + "</li>" + "\n");
        }
    }

    private static String addErrorsToFile(File file, HashMap<Integer, String> lineToErrorMap) throws IOException {
        StringBuilder codeWithErrors = addErrorMessageToCode(lineToErrorMap, file.getPath());
        String currentCodeBlock = new String(codeBlockTemplate);
        currentCodeBlock = currentCodeBlock.replace("$fileName", file.getName());
        currentCodeBlock = currentCodeBlock.replace("$code", codeWithErrors.toString());
        return currentCodeBlock;
    }

    public static HashMap<Integer, String> runNPChecker(String filePath) throws IOException {
        JavaLexer lexer = new JavaLexer(CharStreams.fromFileName(filePath));
        lexer.reset();

        TokenStream tokens = new CommonTokenStream(lexer);

        JavaParser parser = new JavaParser(tokens);

        ParseToAST visitor = new ParseToAST();
        visitor.visitCompilationUnit((parser.compilationUnit()));
        return visitor.getLineToErrorMap();
    }
}
