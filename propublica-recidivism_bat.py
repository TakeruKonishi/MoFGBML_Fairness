# -*- coding: utf-8 -*-

import sys
from pathlib import Path

from fairness_batch import detection_async, detection_async_parallel

def run(Dataset):
    # 対象データセットはファイル末尾の DatasetList で指定する。
    # 以下の設定は DatasetList に挙げた各データセットに適用する。
    # 実験ごとに選ぶ目的関数。全 MOP の第1目的は 1-Gmean。
    # 追加目的は 0=なし、1=ルール数、2=DPdiff、3=FPRdiff、4=PPVdiff、
    # 5=ルール数+DPdiff、6=ルール数+FPRdiff、7=ルール数+PPVdiff、100=ID。
    # 有効な番号は 0～7 と100のみ。旧番号とは対応が異なるため、過去の結果と出力先を分ける。
    mopIndex = 1

    # 探索シード。現在は全 fold 共通の100。複数シードの比較では値と出力先を変える。
    seed = 100

    # ID の出力と入力表現を実験に合わせて指定する。次の例は dataset/ 用。
    # 通常版 "propublica-recidivism" を元の特徴量で使い、ID 無効にする場合
    #   sensitiveIndex = -1、binaryGroupInput = False（MOP 0～7）。
    # 敏感属性の入力列を除く "propublica-recidivism_remove_a" を使う場合
    #   sensitiveIndex = -1、binaryGroupInput = False（MOP 0～7）。
    # 通常版の敏感属性を二値群に置換して ID も計算する場合
    #   sensitiveIndex = 3、binaryGroupInput = True（MOP 0～7・100）。
    # MOP 100 では ID が最適化目的なので、上記の ID 有効設定を使う。
    # 二値化した MOP 100 と同じ入力表現で比較する MOP にも、その設定を使う。
    # -1 は ID 計算の無効化を表す。入力列の除去は Dataset の _remove_a 版の選択で行う。
    # ID 無効時は結果 CSV の ID_Dtra / ID_Dtst が NaN になる。
    # binaryGroupInput=True は読込時に群 a=0 を -1、a=1 を -2 として指定列へ代入する。
    sensitiveIndex = -1
    binaryGroupInput = False

    # PC を替えたときや実行資源を調整するときに見直す設定。
    # javaCommand は None で自動検出。Java のコマンド名または実行ファイルのパスも指定可能。
    javaCommand = None
    initialHeap = "1g"  # Java 1本の初期ヒープ容量。例 "512m"。
    maxHeap = "8g"  # Java 1本の最大ヒープ容量。例 "4g"。
    maxWorkers = None  # None は Python の既定値。Java の同時起動数を指定する場合は正の整数。
    parallelCores = 5  # Java 1本あたりのルール学習用並列数。

    # 配置を変えたときに見直す設定。相対パスは workDir 基準、絶対パスも指定可能。
    # workDir には consts.properties を置く。評価予算・個体群サイズは同ファイルで指定する。
    workDir = Path(__file__).resolve().parent
    # 全 MOP 共通の JAR。依存ライブラリは、この JAR と同じ場所の dependency/ に置く。
    jarFile = Path("target") / "MoFGBML-23.0.0-SNAPSHOT-Fairness.jar"
    # データの親フォルダ。実際の入力は datasetRoot / Dataset / ファイル名。
    datasetRoot = Path("dataset")

    # 実験ごとに実行する分割を指定。i は反復番号、j は fold 番号。
    repeatIndices = range(3)  # i=0,1,2。例 range(1) で i=0 のみ。
    foldIndices = range(10)  # j=0～9。例 [1, 3] で fold 1 と3のみ。

    # 結果を別の実験として保存するときは、この名前または下の experimentID を変更する。
    # 出力先は ROOTFOLDER / algorithmID / (Dataset + "_" + experimentID)。
    # ROOTFOLDER の既定値は results。同一出力先の結果 CSV は再実行時に上書きされる。
    # 例 f"Fairness/{Dataset}{mopIndex}_seed{seed}_v2" でシード・実験版を名前に含める。
    algorithmID = f"Fairness/{Dataset}{mopIndex}"
    if binaryGroupInput:
        algorithmID += "_binary-group"

    # 上の設定から各 fold の実行引数を作る。
    # 入力ファイルの命名規則を変えたときは、下の trainFile/testFile を両方変更する。
    requests = [{
        "java": javaCommand,
        "initialHeap": initialHeap,
        "maxHeap": maxHeap,
        "workDir": workDir,
        "dataset": Dataset,
        "jarFile": jarFile,
        "algorithmID": algorithmID,
        "experimentID": f"trial{i}{j}",  # 試行名。例 f"trial{i}{j}_seed{seed}"。
        "parallelCores": parallelCores,
        # 学習・テストに同じ i,j を使い、同じ分割のペアを指定する。
        "trainFile": datasetRoot / Dataset / f"a{i}_{j}_{Dataset}-10tra.dat",
        "testFile": datasetRoot / Dataset / f"a{i}_{j}_{Dataset}-10tst.dat",
        "mopIndex": mopIndex,
        "seed": seed,
        "sensitiveIndex": sensitiveIndex,
        "binaryGroupInput": binaryGroupInput,
    } for i in repeatIndices for j in foldIndices]

    for result in detection_async_parallel(requests, max_workers=maxWorkers):
        print(result)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        raise SystemExit("Edit the settings in this Python file and run it without command-line arguments.")
    # 実験ごとに対象を選択する。dataset/ にあるフォルダ名を指定する。
    # 通常版は "propublica-recidivism"、入力列除去版は "propublica-recidivism_remove_a"。
    # 複数指定時は、上の run() の実験設定で各データセットを順に実行する。
    DatasetList = ["propublica-recidivism"]
    for dataset in DatasetList:
        run(dataset)
