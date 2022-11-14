package ui;

import org.antlr.v4.runtime.*;
import parser.JavaLexer;
import parser.JavaParser;

import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        JavaLexer lexer = new JavaLexer(CharStreams.fromFileName("input.txt"));
        for (Token token : lexer.getAllTokens()) {
            System.out.println(token);
        }
        lexer.reset();
        TokenStream tokens = new CommonTokenStream(lexer);
        System.out.println("Done tokenizing");

        JavaParser parser = new JavaParser(tokens);
        System.out.println("Done parsing");


    }
}