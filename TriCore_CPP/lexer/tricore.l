%{
#include <stdio.h>
%}

%option noyywrap

%%
"int"|"float"|"bool"|"char"|"string"|"void"   { printf("KEYWORD: %s\n", yytext); }
"if"|"else"|"while"|"for"|"print"|"return"  { printf("KEYWORD: %s\n", yytext); }
"true"|"false"                              { printf("BOOLEAN: %s\n", yytext); }
[0-9]+(\.[0-9]+)?                            { printf("NUMBER: %s\n", yytext); }
[A-Za-z_][A-Za-z0-9_]*                       { printf("IDENTIFIER: %s\n", yytext); }
"=="|"!="|"<="|">="|"&&"|"||"               { printf("OPERATOR: %s\n", yytext); }
[+\-*\/%=<>{}()[\],;!]                       { printf("SYMBOL: %s\n", yytext); }
[ \t\r\n]+                                   { /* skip whitespace */ }
"//"[^\n]*                                   { /* skip line comment */ }
.                                            { printf("OTHER: %s\n", yytext); }
%%
