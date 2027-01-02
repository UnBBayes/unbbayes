/**
 * 
 */
package unbbayes.prs.oobn.resources;

import java.util.ListResourceBundle;

/**
 * @author Shou Matsumoto
 *
 */
public class Resources_ja extends ListResourceBundle {

	/**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * The resources
	 */
	static final Object[][] contents =
	{	{"OOBNExceptionMessage","基本OOBNエラー"},
		//{"compileToolTip","Compile OOBN using current class"},
		

		{"DuplicateOOBNClassExceptionMessage","同じOOBNクラスが二つ発見されました"},
		
		{"InputNodeHasNoParents", "入力ノードに親は付けられません"},
		{"InstanceOutputNodeHasNoParents", "インスタンスの出力ノードに親は付けられません"},
		{"InstanceInputNodeHasNoMultipleParents", "インスタンスの入力ノードには多数の親を付けられません"},
		{"sameNodeInTwoInputs", "コンパイルしませんでした。インスタンス {0} の入力 \"{1}\" と \"{2}\" の両方が、同じノード \"{3}\" に接続されています。\n1つのノードは、インスタンスの入力1つにだけ接続できます。どちらかの入力を別のノードに接続してください。"},
		{"NoNodeIsParentOf2InstanceInput","同じノードは多数のインスタンス入力ノードに繋げられません"},
		{"PleaseAddParentToInstanceInputNodes","入力ノードと繋げて下さい"},
		{"PleaseAddChildToInstanceOutputNodes", "出力ノードと繋げて下さい"},
		{"InstanceInputTypeCompatibilityFailed", "ノードタイプが不正です。ノードのステートの数と名前をチェックして下さい"},
		{"ClassCycleFound", "サイクルが発見されました: どれかのクラスが自らを包容しています"},
		{"instancesInCircle", "コンパイルできません。インスタンスが円を描くようにノードを共有しているため、計算できません。\nノード {0} は {1} と {2} にありますが、\nその間にある {3} では使われていません。\nこれらのインスタンスのノードを一つのクラスにまとめて下さい。"},
		{"partsNotConnected", "コンパイルできません。クラスの中につながっていない部分があります。\nノード \"{2}\" ({3}) は、ノード \"{0}\" ({1}) とつながっていません。\nそれぞれの部分をつなぐか、別々のクラスに分けて下さい。"},
		{"sameFullName", "コンパイルできません。二つのノードが同じ名前 {0} になります。\nインスタンスの中のノードには、その前にインスタンスの名前が付くからです。\nそれは {1} と {2} です。\nどちらかのノードかインスタンスの名前を変えて下さい。"},
	};

}
