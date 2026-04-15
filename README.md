# CorteVideo2Gb

Uma ferramenta profissional e eficiente para manipulação de arquivos de vídeo, otimizada para lidar com arquivos grandes (como indica o nome do projeto). Desenvolvida em Kotlin, a aplicação foca na modularidade e escalabilidade, seguindo rigorosamente os princípios **SOLID**.

## 📌 Visão Geral

O **CorteVideo2Gb** oferece um conjunto robusto de ferramentas para processamento de vídeo e áudio. Seja para cortar segmentos específicos, unir múltiplos clipes, ou analisar metadados de mídia, o sistema proporciona um fluxo de trabalho seguro, eficiente e fácil de manter.

A arquitetura do projeto foi desenhada visando baixo acoplamento e alta coesão. Cada módulo é responsável por uma etapa específica do processo de manipulação de mídia, permitindo fácil expansão para suportar novos formatos ou integrar ferramentas adicionais (como FFmpeg/FFprobe) no futuro.

## ✨ Funcionalidades (Features)

- ✂️ **Corte de Vídeos (`cut`)**: Extração de trechos específicos de vídeos grandes sem perda de qualidade.
- 🔗 **Junção de Vídeos (`join` & `merge`)**: Concatenação e mesclagem de arquivos de mídia preservando sincronia de áudio e vídeo.
- 🎵 **Manipulação de Áudio (`audio`)**: Separação, extração e edição de faixas de áudio nativas dos vídeos.
- 📺 **Análise e Tratamento de Mídia (`video` & `analysis`)**: Leitura de metadados, validação de arquivos e geração de relatórios de mídia.
- 🖼️ **Interface Gráfica (`ui`)**: Uma interface amigável utilizando Swing + FlatLaf para facilitar a interação do usuário.
- 📦 **Injeção e Gestão de Dependências (`dependencies`)**: Fluxos de inicialização e gestão de ciclos de vida dos componentes internos.

## 🏗️ Arquitetura e Fluxo de Dados

O design interno foi pensado utilizando os ideais do **SOLID**, garantindo que cada componente seja substituível e testável:

1. **S (Single Responsibility Principle)**: Cada pacote (e.g., `cut`, `audio`, `merge`) possui responsabilidades bem delimitadas. O pacote `ui` lida puramente com a visualização, enquanto as regras de negócio de mídia ficam isoladas.
2. **O (Open/Closed Principle)**: Interfaces e classes abstratas de processamento de mídia permitem que novos formatos ou ferramentas externas sejam adicionados sem modificar o código existente.
3. **L (Liskov Substitution Principle)**: Contratos bem definidos para operações em arquivos de vídeo garantem comportamentos consistentes independentemente da implementação subjacente.
4. **I (Interface Segregation Principle)**: Interfaces específicas evitam que componentes dependam de métodos que não utilizam.
5. **D (Dependency Inversion Principle)**: O pacote `dependencies` e o `ApplicationDependencies.kt` gerenciam o ciclo de vida e a injeção, reduzindo o acoplamento direto entre classes de alto nível e implementações de baixo nível.

### 🔄 Fluxo Principal

1. **Inicialização**: O aplicativo é lançado a partir do `Main.kt`, que inicializa a injeção de dependências (`ApplicationDependencies.kt`).
2. **Interação**: A camada `ui` (Interface Gráfica) recebe as requisições do usuário (seleção de arquivos, tempos de corte, etc).
3. **Validação**: O pacote `analysis` verifica a integridade do arquivo de entrada e seus metadados.
4. **Processamento**: Dependendo da ação escolhida, a requisição é delegada aos módulos de domínio (`cut`, `join`, `merge`, `audio`, etc.).
5. **Finalização**: O resultado do processamento é salvo, os recursos são liberados adequadamente, e o usuário recebe feedback visual da operação.

## 🛠️ Tecnologias Utilizadas

- **Linguagem**: [Kotlin (JVM)](https://kotlinlang.org/) (Versão mínima: 21)
- **Interface Gráfica**: Java Swing + [FlatLaf](https://www.formdev.com/flatlaf/) (para uma UI moderna e consistente)
- **Manipulação de Dados**: [Gson](https://github.com/google/gson) para parseamento e serialização de objetos e configurações.
- **Logging**: SLF4J + Logback para registros detalhados de operação e debug.
- **Build System**: [Gradle](https://gradle.org/) (Kotlin DSL)

## 🚀 Como Executar

### Pré-requisitos
- **Java Development Kit (JDK) 21** ou superior.
- (Opcional) Instalação do **FFmpeg** configurada no PATH do sistema operacional (caso o sistema utilize a CLI do FFmpeg nativa para processamentos).

### Compilação e Execução (via Terminal)

1. **Clone este repositório**:
   ```bash
   git clone https://github.com/seu-usuario/CorteVideo2Gb.git
   cd CorteVideo2Gb
   ```

2. **Execute o projeto diretamente pelo Gradle**:
   ```bash
   ./gradlew run
   ```
   *(No Windows, use `gradlew.bat run`)*

### Construindo o Executável (JAR)

Para gerar um arquivo `.jar` executável:
```bash
./gradlew jar
```
O arquivo gerado estará localizado em `build/libs/`. Você pode executá-lo com:
```bash
java -jar build/libs/CorteVideo2Gb-1.6.4.jar
```

## 🤝 Contribuição

Contribuições são bem-vindas! Se você deseja adicionar suporte a um novo formato de vídeo, melhorar a performance de extração, ou aprimorar a interface, por favor:

1. Faça um *fork* do repositório.
2. Crie uma branch para a sua *feature* (`git checkout -b feature/minha-feature`).
3. Siga os padrões **SOLID** na sua implementação.
4. Realize o commit (`git commit -m 'feat: Adiciona nova funcionalidade XYZ'`).
5. Dê um push na branch (`git push origin feature/minha-feature`).
6. Abra um **Pull Request**.

## 📄 Licença

Desenvolvido por **Dhionatã**.
Todos os direitos reservados.
