package cilabo.labo.developing.fairness;

import java.io.File;

import cilabo.main.AbstractArgs;
import cilabo.main.Consts;
import cilabo.utility.Output;

public class CommandLineArgs extends AbstractArgs {
	// ************************************************************
	/** データセット名 */
	public static String dataName;
	/** 実験設定の識別用ID (results/*) */
	public static String algorithmID;
	/** 実験設定の識別用ID (results/*\/iris_*) */
	public static String experimentID;
	/** ForkJoinPoolの並列コア数 */
	public static int parallelCores;
	/** 学習用データセット ファイル名 */
	public static String trainFile;
	/** 評価用データセット ファイル名 */
	public static String testFile;

	/**
	 * 全 MOP の第1目的は 1-Gmean。追加目的は
	 * 0: なし、1: ルール数、2: DPdiff、3: FPRdiff、4: PPVdiff、
	 * 5: ルール数・DPdiff、6: ルール数・FPRdiff、7: ルール数・PPVdiff、100: ID。
	 */
	public static int mopIndex;

	/** シード **/
	public static int seed;

	/** センシティブ属性が AttributeVector 内の何番目か（0 始まり） */
	public static int sensitiveIndex;
	/** 指定された入力列を二値の群ラベルで置き換える。 */
	public static boolean binaryGroupInput;


	// ************************************************************
	@Override
	protected void load(String[] args) {
		if (args.length < 9 || args.length > 10
				|| (args.length == 10 && !"binary-group".equals(args[9]))) {
			throw new IllegalArgumentException(
					"Expected dataset algorithm experiment cores train test mop seed sensitiveIndex [binary-group]");
		}

		dataName = args[0];

		algorithmID = args[1];

		experimentID = args[2];

		parallelCores = Integer.parseInt(args[3]);

		trainFile = args[4];
		testFile = args[5];

		mopIndex = Integer.parseInt(args[6]);
		if ((mopIndex < 0 || mopIndex > 7) && mopIndex != 100) {
			throw new IllegalArgumentException("Unknown MOP " + mopIndex + "; supported: 0-7, 100");
		}

		seed = Integer.parseInt(args[7]);

		sensitiveIndex = Integer.parseInt(args[8]);
		binaryGroupInput = args.length == 10;
		if (sensitiveIndex < -1 || (sensitiveIndex < 0 && (mopIndex == 100 || binaryGroupInput))) {
			throw new IllegalArgumentException("MOP 100 and binary-group require a sensitive input column; use -1 to disable ID");
		}
		if (dataName.endsWith("_remove_a") && sensitiveIndex >= 0) {
			throw new IllegalArgumentException("A _remove_a dataset has no sensitive input column; use -1");
		}

		Consts.ALGORITHM_ID_DIR = Consts.ROOTFOLDER + File.separator + algorithmID;
		Consts.EXPERIMENT_ID_DIR = Consts.ALGORITHM_ID_DIR + File.separator + dataName + "_" + experimentID;
		Output.mkdirs(Consts.EXPERIMENT_ID_DIR);
	}
}
