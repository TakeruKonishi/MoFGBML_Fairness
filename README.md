# MoFGBML_Fairness
**本リポジトリについて**

AIの倫理的・社会的リスクに対処するため，透明性と公平性への関心が高まっており，透明性の高いAIにおいて公平性を考慮する様々なアプローチが注目を集めています．特に，本質的に解釈可能なモデルは，その内部機構の理解に基づいて公平性を扱うことができるため，透明性と公平性が重要となる場面で有用です．ファジィシステムは，現実世界の不確実性を考慮した柔軟な意思決定を可能にする代表的な本質的に解釈可能なモデルです．多目的ファジィ遺伝的機械学習（Multi-objective Fuzzy Genetics-based Machine Learning: MoFGBML）は，進化型多目的最適化アルゴリズムを用いることで，複数の目的間のトレードオフを考慮した多数のファジィ識別器を生成します．本リポジトリでは，精度と公平性を同時に最適化するMoFGBMLを実行することができます．


**依存関係について**  

jMetal等のライブラリを使用しているため，ソースコードだけでは，依存関係でエラーが起こる可能性があります．ビルドツールにMavenを使うことで，依存関係のエラーを解決しています．


**簡単な使い方** 

本リポジトリはMavenプロジェクトになっているので，EclipseなどのIDEを使って開いてください．pom.xmlに依存関係を定義しているので，Eclipseであれば，`pom.xmlを右クリック → 実行 → 3 Maven install`を実行することで，依存関係のエラーが解決できます．


**実行可能JARファイルの生成**

`pom.xml` のあるフォルダで `mvn clean package` を実行してください（Maven と JDK が必要です）．Eclipse では `pom.xmlを右クリック → 実行 → Maven build` のゴールに `clean package` を指定します．エントリーポイントは `cilabo.labo.developing.fairness.Fairness_Main` に設定済みです．

生成物は `target/MoFGBML-23.0.0-SNAPSHOT-Fairness.jar` と `target/dependency/` です．実行時には JAR と同じフォルダに `dependency/` を置いてください．


**その他**  

適宜データセットを追加，constsを変更して使用してください．

# MoFGBML_Fairness
**About this repository**

To address the ethical and social risks of AI, there is growing interest in transparency and fairness, and various approaches to incorporating fairness into highly transparent AI have attracted significant attention. In particular, inherently interpretable models are useful in scenarios where transparency and fairness are important because they enable fairness to be addressed based on an understanding of their internal mechanisms. Fuzzy systems are representative inherently interpretable models that enable flexible decision-making while accounting for real-world uncertainties. Multi-objective Fuzzy Genetics-based Machine Learning (MoFGBML) uses an evolutionary multi-objective optimization algorithm to generate multiple fuzzy classifiers that account for trade-offs among multiple objectives. This repository enables users to run MoFGBML that simultaneously optimizes accuracy and fairness.


**About dependencies**

Since this repository uses libraries such as jMetal, dependency errors may occur when using the source code alone. Maven is used as a build tool to manage dependencies and resolve these errors.


**Basic usage**

This repository is organized as a Maven project. Please open it using an IDE such as Eclipse. Since the dependencies are defined in `pom.xml`, Eclipse users can resolve dependency errors by selecting `Right-click pom.xml → Run As → 3 Maven install`.


**Generating an executable JAR file**

Run `mvn clean package` in the directory containing `pom.xml` (Maven and a JDK are required). In Eclipse, right-click `pom.xml`, select Run As → Maven build, and specify `clean package` as the build goals. The entry point is already configured as `cilabo.labo.developing.fairness.Fairness_Main`.

The generated outputs are `target/MoFGBML-23.0.0-SNAPSHOT-Fairness.jar` and `target/dependency/`. When running the JAR file, ensure that the `dependency/` directory is located in the same directory as the JAR file.


**Other**

Please add datasets and modify `consts` as needed.