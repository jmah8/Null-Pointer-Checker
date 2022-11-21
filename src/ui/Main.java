package ui;

import ast.CompilationUnit;
import org.antlr.v4.runtime.*;
import org.w3c.dom.Node;
import parser.JavaLexer;
import parser.JavaParser;
import parser.ParseToAST;

import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        JavaLexer lexer = new JavaLexer(CharStreams.fromFileName("input.txt"));
        for (Token token : lexer.getAllTokens()) {
//            System.out.println(token);
        }
        lexer.reset();
        TokenStream tokens = new CommonTokenStream(lexer);
        System.out.println("Done tokenizing");

        JavaParser parser = new JavaParser(tokens);
        System.out.println("Done parsing");

        ParseToAST visitor = new ParseToAST();
        System.out.println("Done visiting");
        CompilationUnit compilationUnit =  visitor.visitCompilationUnit((parser.compilationUnit()));

        int x =2;
    }
}