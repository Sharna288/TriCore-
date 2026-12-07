%{
#include <stdio.h>
int yylex(void);
void yyerror(const char *);
%}

%token INT FLOAT BOOL CHAR STRING VOID
%token IF ELSE WHILE FOR PRINT RETURN
%token IDENTIFIER NUMBER FLOAT_NUMBER BOOLEAN
%token STRING_LITERAL CHAR_LITERAL
%token EQ NE LE GE AND OR

%%
program:
    /* empty */
  | program statement
;

statement:
    declaration
  | assignment
  | print_statement
  | if_statement
  | while_statement
  | block
;

declaration:
    type IDENTIFIER ';'
  | type IDENTIFIER '=' expression ';'
;

type:
    INT | FLOAT | BOOL | CHAR | STRING | VOID
;

assignment:
    IDENTIFIER '=' expression ';'
;

print_statement:
    PRINT '(' expression ')' ';'
;

if_statement:
    IF '(' expression ')' statement
  | IF '(' expression ')' statement ELSE statement
;

while_statement:
    WHILE '(' expression ')' statement
;

block:
    '{' program '}'
;

expression:
    logical_or
;

logical_or:
    logical_and | logical_or OR logical_and
;

logical_and:
    equality | logical_and AND equality
;

equality:
    relational | equality EQ relational | equality NE relational
;

relational:
    additive | relational '<' additive | relational '>' additive
  | relational LE additive | relational GE additive
;

additive:
    multiplicative | additive '+' multiplicative | additive '-' multiplicative
;

multiplicative:
    unary | multiplicative '*' unary | multiplicative '/' unary | multiplicative '%' unary
;

unary:
    primary | '-' unary | '!' unary
;

primary:
    NUMBER | FLOAT_NUMBER | BOOLEAN | STRING_LITERAL | CHAR_LITERAL
  | IDENTIFIER | '(' expression ')'
;
%%
