;; Copyright © 2026 Bruno Burke
;; Copyright © 2020-2026 FH Münster and contributors
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.tree-test
  (:require [clj-helper.tree :as tree]
            #?(:clj [clojure.test :refer [deftest is testing]]
               :cljs [cljs.test :refer-macros [deftest is testing]])))

(def sample-tree
  [{:id :a
    :title "A"
    :children [{:id :aa :title "AA" :children []}
               {:id :ab :title "AB" :children []}]}
   {:id :b :title "B"}
   {:id :c
    :title "C"
    :children [{:id :ca :title "CA"}
               {:id :cb
                :title "CB"
                :children [{:id :cba :title "CBA"}]}]}])

(deftest id-equality-test
  (testing "id=? handles exact matches, keyword/string equivalence, numbers, and nil"
    (is (true? (tree/id=? :a :a)))
    (is (true? (tree/id=? :a "a")))
    (is (true? (tree/id=? "a" :a)))
    (is (true? (tree/id=? 42 42)))
    (is (true? (tree/id=? nil nil)))
    (is (false? (tree/id=? 42 "42")))
    (is (false? (tree/id=? nil "a")))
    (is (false? (tree/id=? :foo/bar :bar)))))

(deftest lookup-and-navigation-test
  (testing "get-node and missing/empty paths"
    (is (nil? (tree/get-node sample-tree [])))
    (is (nil? (tree/get-node nil [:a])))
    (is (nil? (tree/get-node sample-tree [:missing])))
    (is (nil? (tree/get-node sample-tree [:a :missing])))
    (is (= {:id :b :title "B"} (tree/get-node sample-tree [:b])))
    (is (= {:id :cba :title "CBA"} (tree/get-node sample-tree ["c" :cb "cba"]))))

  (testing "parent helpers"
    (is (nil? (tree/parent-path [])))
    (is (nil? (tree/parent-path [:a])))
    (is (= [:c :cb] (tree/parent-path [:c :cb :cba])))
    (is (= {:id :c :title "C" :children [{:id :ca :title "CA"}
                                         {:id :cb :title "CB" :children [{:id :cba :title "CBA"}]}]}
           (tree/parent-node sample-tree [:c :ca])))
    (is (false? (tree/has-parent? sample-tree [:a])))
    (is (false? (tree/has-parent? sample-tree [:c :missing])))
    (is (true? (tree/has-parent? sample-tree [:c :cb :cba]))))

  (testing "first-child and has-children?"
    (is (= {:id :aa :title "AA" :children []} (tree/first-child sample-tree [:a])))
    (is (= [:a :aa] (tree/first-child-path sample-tree [:a])))
    (is (nil? (tree/first-child sample-tree [:b])))
    (is (nil? (tree/first-child-path sample-tree [:b])))
    (is (true? (tree/has-children? sample-tree [:c :cb])))
    (is (false? (tree/has-children? sample-tree [:a :aa]))))

  (testing "sibling navigation"
    (is (= [:a] (tree/next-sibling-path sample-tree [])))
    (is (nil? (tree/next-sibling-path [] [])))
    (is (= [:b] (tree/next-sibling-path sample-tree [:a])))
    (is (nil? (tree/next-sibling-path sample-tree [:c])))
    (is (= [:a :ab] (tree/next-sibling-path sample-tree [:a :aa])))
    (is (nil? (tree/next-sibling-path sample-tree [:a :ab])))
    (is (nil? (tree/prev-sibling-path sample-tree [])))
    (is (nil? (tree/prev-sibling-path sample-tree [:a])))
    (is (= [:b] (tree/prev-sibling-path sample-tree [:c])))
    (is (= [:a :aa] (tree/prev-sibling-path sample-tree [:a :ab])))
    (is (= {:id :b :title "B"} (tree/next-sibling sample-tree [:a])))
    (is (= {:id :b :title "B"} (tree/prev-sibling sample-tree [:c])))
    (is (true? (tree/has-next-sibling? sample-tree [:a])))
    (is (false? (tree/has-next-sibling? sample-tree [:c])))
    (is (false? (tree/has-prev-sibling? sample-tree [:a])))
    (is (true? (tree/has-prev-sibling? sample-tree [:c])))))

(deftest mutation-and-traversal-test
  (testing "insert-node at root, nested, and by position"
    (let [t1 (tree/insert-node sample-tree [] {:id :d :title "D"})
          t2 (tree/insert-node sample-tree [] {:id :x :title "X"} {:position 1})
          t3 (tree/insert-node sample-tree [:b] {:id :ba :title "BA"})
          t4 (tree/insert-node sample-tree [:missing] {:id :z})]
      (is (= 4 (count t1)))
      (is (= :d (:id (last t1))))
      (is (= :x (:id (second t2))))
      (is (= [{:id :ba :title "BA"}] (:children (tree/get-node t3 [:b]))))
      (is (= sample-tree t4))))

  (testing "update-node and remove-node"
    (let [updated (tree/update-node sample-tree [:c :cb :cba] #(assoc % :title "Updated"))
          removed-leaf (tree/remove-node sample-tree [:a :aa])
          removed-root (tree/remove-node sample-tree [:b])]
      (is (= "Updated" (:title (tree/get-node updated [:c :cb :cba]))))
      (is (= sample-tree (tree/update-node sample-tree [] #(assoc % :x 1))))
      (is (= sample-tree (tree/update-node sample-tree [:missing] #(assoc % :x 1))))
      (is (= [{:id :ab :title "AB" :children []}]
             (:children (tree/get-node removed-leaf [:a]))))
      (is (= [:a :c] (mapv :id removed-root)))
      (is (= sample-tree (tree/remove-node sample-tree [])))
      (is (= sample-tree (tree/remove-node sample-tree [:missing])))))

  (testing "move-node moves safely and blocks self/descendant cycles"
    (is (true? (tree/ancestor-path? [:c] [:c :cb :cba])))
    (is (true? (tree/ancestor-path? [:c] [:c])))
    (is (false? (tree/ancestor-path? [] [:c])))
    ;; Cycle guard: cannot move :c into :c or :c/:cb
    (is (= sample-tree (tree/move-node sample-tree [:c] [:c])))
    (is (= sample-tree (tree/move-node sample-tree [:c] [:c :cb])))
    ;; Missing source returns unchanged
    (is (= sample-tree (tree/move-node sample-tree [:missing] [:a])))
    ;; Valid cross-branch move with position
    (let [moved (tree/move-node sample-tree [:c :cb] [:a] {:position 1})]
      (is (nil? (tree/get-node moved [:c :cb])))
      (is (= [:aa :cb :ab] (mapv :id (:children (tree/get-node moved [:a])))))
      (is (= {:id :cba :title "CBA"} (tree/get-node moved [:a :cb :cba]))))
    ;; Sibling reorder at root
    (let [reordered (tree/move-node sample-tree [:a] [] {:position 2})]
      (is (= [:b :c :a] (mapv :id reordered)))))

  (testing "collect-vals and flatten-paths"
    (is (= [:a :aa :ab :b :c :ca :cb :cba]
           (tree/collect-vals sample-tree :id)))
    (is (= [[:a] [:a :aa] [:a :ab] [:b] [:c] [:c :ca] [:c :cb] [:c :cb :cba]]
           (tree/flatten-paths sample-tree))))

  (testing "custom :id-key and :children-key"
    (let [custom [{:uid 1 :items [{:uid 2}]}]
          opts {:id-key :uid :children-key :items}]
      (is (= {:uid 2} (tree/get-node custom [1 2] opts)))
      (is (= [[1] [1 2]] (tree/flatten-paths custom opts)))
      (let [moved (tree/move-node custom [1 2] [] opts)]
        (is (= [{:uid 1 :items []} {:uid 2}] moved))))))
