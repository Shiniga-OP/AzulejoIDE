# Auto

O Auto é uma linguagem de configuração com um executor, escrita em Java, para descrever projetos e gerar aplicativos Android. A configuração fica em arquivos `.auto`.

## Como usar

O programa recebe **um único argumento**, no formato `caminho:tarefa`:

```
/caminho/do/modulo:exec-android
```

| Tarefa | O que faz |
|---|---|
| `exec` | Lê o `modulo.auto` e monta o projeto. Sozinha, não gera o APK. |
| `exec-android` | Monta o projeto e gera o APK. |

Se o caminho vier vazio, o programa termina sem fazer nada. Uma tarefa desconhecida também é ignorada.

## Arquivos

| Arquivo | Onde fica | Função |
|---|---|---|
| `modulo.auto` | Na pasta de cada módulo | Configura o módulo. |
| `projeto.auto` | Na raiz do projeto | Lista os módulos. |

As tarefas acima leem apenas o `modulo.auto`. A leitura do `projeto.auto` é feita por `ArquivoAuto.carregar`:

```
modulos = { "app", "biblioteca" }
```

Cada item é o caminho de uma pasta, relativo à raiz, que contém um `modulo.auto`.

## A linguagem

### Atribuição

Um arquivo é uma sequência de pares `chave = valor`:

```
versaoJava = "17"
versaoAlvo = 17
```

### Chaves

- Começam com letra ou `_`.
- Podem continuar com letras, números, `_`, `.` e `/`.
- Se uma chave se repetir no mesmo bloco, vale a última.

### Valores

| Tipo | Exemplo |
|---|---|
| Texto | `"src"` |
| Número | `21` ou `1.0` |
| Bloco | `{ nome = "app", senha = "123" }` |
| Lista | `{ "a.jar", "b.jar" }` |

Blocos e listas usam chaves `{ }`. Se o primeiro item for `chave =`, é um bloco; caso contrário, é uma lista.

### Regras

- Dentro de `{ }`, os itens são separados por vírgula. Uma vírgula depois do último é aceita.
- Fora de `{ }`, **não** se usa vírgula entre os pares.
- Comentários começam com `#` ou `//` e vão até o fim da linha.
- Textos usam aspas duplas e não têm caracteres de escape, portanto não podem conter `"`.
- Não há números negativos nem valores de verdadeiro ou falso.
- Os arquivos são lidos em UTF-8.

## Configuração do módulo

### Exemplo

```
# modulo.auto
java = { "src/main/java" }
versaoJava = "17"
versaoAlvo = "17"

android = {
	res = "src/main/res",
	androidManifest = "src/main/AndroidManifest.xml",
	assets = "src/main/assets",
	sdkMinimo = 21,
	sdkAlvo = 34,
	codigoVersao = 1,
	nomeVersao = "1.0",
	assinar = {
		chave = "chave.jks",
		nome = "minhachave",
		dono = "CN=Fulano",
		senha = "123456",
	},
}

biblis = {
	jars = { "libs/*.jar" },
	jni = "libs/jni",
}
```

Os valores são ilustrativos. Os caminhos são relativos à pasta do módulo.

### Chaves principais

| Chave | Obrigatória | Descrição |
|---|---|---|
| `java` | Não | Pasta de código, ou lista de pastas. |
| `versaoJava` | Não | Versão do Java do código. |
| `versaoAlvo` | Não | Versão do Java gerada. |
| `android` | Sim | Bloco com os dados do aplicativo. |
| `biblis` | Não | Bloco com as bibliotecas. |

### Bloco `android`

| Chave | Obrigatória | Descrição |
|---|---|---|
| `res` | Sim | Pasta de recursos. |
| `androidManifest` | Sim | Arquivo de manifesto. |
| `assinar` | Sim | Dados da assinatura. |
| `assets` | Não | Pasta de arquivos incluídos no APK. |
| `sdkMinimo` | Não | Menor versão do Android aceita. |
| `sdkAlvo` | Não | Versão do Android para a qual o aplicativo é feito. |
| `codigoVersao` | Não | Número interno da versão. |
| `nomeVersao` | Não | Nome da versão exibido ao usuário. |

### Bloco `assinar`

| Chave | Descrição |
|---|---|
| `chave` | Arquivo da chave. Se não existir, é criado. |
| `nome` | Nome da chave. |
| `dono` | Dono do certificado. |
| `senha` | Senha da chave. |

A senha fica em texto puro. Evite publicar esse arquivo.

### Bloco `biblis`

| Chave | Descrição |
|---|---|
| `jars` | Padrão ou lista de padrões de arquivos `.jar`. |
| `jni` | Pasta das bibliotecas nativas. |

## Ambiente

Para cada recurso, o Auto procura nesta ordem:

| Recurso | Ordem de busca |
|---|---|
| SDK do Android | propriedade `android.home`, variável `ANDROID_HOME`, variável `ANDROID_SDK_ROOT` |
| `android.jar` | propriedade `android.jar`, pasta `platforms` do SDK, raiz do SDK |
| `aapt2` | propriedade `aapt2`, variável `AAPT2_PATH`, pasta `build-tools` do SDK |
| Biblioteca de funções anônimas | propriedade `lambdas.jar`, variável `LAMBDAS_JAR` (opcional) |

Nas pastas `platforms` e `build-tools`, é escolhida a subpasta de versão mais alta.

## Funcionamento interno

```
texto .auto → Tokenizador → AnalisadorAuto → árvore de No → Auto
```

| Classe | Responsabilidade |
|---|---|
| `Auto` | Ponto de entrada e execução das tarefas. |
| `ArquivoAuto` | Localiza e lê os arquivos `.auto`. |
| `Tokenizador` | Divide o texto em símbolos. |
| `AnalisadorAuto` | Confere a gramática e monta a árvore. |
| `No` | Representa um valor: texto, número, bloco ou lista. |
| `AutoErro` | Erro com mensagem e número da linha. |
| `Ambiente` | Localiza as ferramentas do Android. |

### Gramática

```
arquivo = par*
par     = PALAVRA "=" valor
valor   = TEXTO | NUMERO | bloco
bloco   = "{" [ par ("," par)* [","] | valor ("," valor)* [","] ] "}"
```

## Erros

Os erros de leitura e de gramática terminam com o número da linha, por exemplo:

```
Texto sem aspas de fechamento (linha 3)
```

Quando o arquivo não pode ser lido, a linha informada é `0`. A falta de `android`, `res`, `androidManifest`, `assinar` ou `chave` gera um erro com o nome do que falta, sem número de linha.

## Limitações conhecidas

- Um argumento sem `:` causa erro de índice.
- Caminhos que contêm `:` (como `C:\` no Windows) são divididos no lugar errado.
