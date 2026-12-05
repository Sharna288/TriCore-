%{
#include <stdio.h>
%}

%option noyywrap

%%

"int"       { printf("KEYWORD: %s\n", yytext); }
"float"     { printf("KEYWORD: %s\n", yytext); }
"char"      { printf("KEYWORD: %s\n", yytext); }
"if"        { printf("KEYWORD: %s\n", yytext); }
"else"      { printf("KEYWORD: %s\n", yytext); }
"while"     { printf("KEYWORD: %s\n", yytext); }
"return"    { printf("KEYWORD: %s\n", yytext); }
"print"     { printf("KEYWORD: %s\n", yytext); }

[ \t\n]+    { /* Ignore whitespace */ }

.           { printf("OTHER: %s\n", yytext); }

%%

int main()
{
    printf("===== TriCore Lexer =====\n");
    yylex();
    return 0;
}
