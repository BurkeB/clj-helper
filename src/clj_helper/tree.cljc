;; Copyright © 2026 Bruno Burke
;; Copyright © 2020-2026 FH Münster and contributors
;;
;; This program and the accompanying materials are made available under the
;; terms of the Eclipse Public License 2.0 which is available at
;; https://www.eclipse.org/legal/epl-2.0/
;;
;; SPDX-License-Identifier: EPL-2.0

(ns clj-helper.tree
  "Cross-platform utilities for navigating and transforming ID-path-addressed
   hierarchical trees (vectors of node maps)."
  (:require [clj-helper.vector :as v]))

(defn id=?
  "Compares two node IDs for equality.
   Treats a keyword and its matching string representation as equal
   (e.g., `:abc` and `\"abc\"`), while safely handling numbers, UUIDs, and nil."
  [a b]
  (cond
    (= a b) true
    (and (keyword? a) (string? b)) (= a (keyword b))
    (and (string? a) (keyword? b)) (= (keyword a) b)
    :else false))

(defn- resolve-opts [{:keys [id-key children-key] :as opts}]
  [(or id-key :id)
   (or children-key :children)
   (or (:id=? opts) id=?)])

(defn child-index
  "Returns the 0-based index of the first node in `nodes` whose ID matches `id`,
   or `nil` if not found."
  ([nodes id] (child-index nodes id nil))
  ([nodes id opts]
   (let [[id-key _ eq?] (resolve-opts opts)]
     (first
      (keep-indexed (fn [i node]
                      (when (eq? (get node id-key) id)
                        i))
                    nodes)))))

(defn find-child
  "Returns the first node in `nodes` whose ID matches `id`, or `nil`."
  ([nodes id] (find-child nodes id nil))
  ([nodes id opts]
   (let [[id-key _ eq?] (resolve-opts opts)]
     (some #(when (eq? (get % id-key) id) %) nodes))))

(defn get-node
  "Locates and returns the node at sequential ID `path` in `tree`,
   or `nil` if `path` is empty or any segment is missing."
  ([tree path] (get-node tree path nil))
  ([tree path opts]
   (when (seq path)
     (let [[_ children-key _] (resolve-opts opts)]
       (loop [nodes tree
              p path]
         (when-let [id (first p)]
           (when-let [node (find-child nodes id opts)]
             (if-let [more (next p)]
               (recur (get node children-key) more)
               node))))))))

(defn parent-path
  "Returns the parent path of `path`, or `nil` if `path` has fewer than 2 segments."
  [path]
  (when (> (count path) 1)
    (vec (pop (vec path)))))

(defn parent-node
  "Returns the parent node of `path` in `tree`, or `nil` if at root or missing."
  ([tree path] (parent-node tree path nil))
  ([tree path opts]
   (when-let [pp (parent-path path)]
     (get-node tree pp opts))))

(defn has-parent?
  "Returns `true` if `path` exists in `tree` and has a parent node."
  ([tree path] (has-parent? tree path nil))
  ([tree path opts]
   (boolean (and (> (count path) 1)
                 (some? (get-node tree path opts))))))

(defn first-child
  "Returns the first direct child node of the node at `path`, or `nil`."
  ([tree path] (first-child tree path nil))
  ([tree path opts]
   (let [[_ children-key _] (resolve-opts opts)]
     (when-let [node (get-node tree path opts)]
       (first (get node children-key))))))

(defn first-child-path
  "Returns the path to the first direct child of `path`, or `nil`."
  ([tree path] (first-child-path tree path nil))
  ([tree path opts]
   (let [[id-key _ _] (resolve-opts opts)]
     (when-let [child (first-child tree path opts)]
       (conj (vec path) (get child id-key))))))

(defn has-children?
  "Returns `true` if the node at `path` has at least one child."
  ([tree path] (has-children? tree path nil))
  ([tree path opts]
   (boolean (some? (first-child tree path opts)))))

(defn next-sibling-path
  "Returns the path to the next sibling of `path` in `tree`.
   When `path` is empty, returns the path to the first root node if `tree` is non-empty."
  ([tree path] (next-sibling-path tree path nil))
  ([tree path opts]
   (let [[id-key children-key _] (resolve-opts opts)]
     (cond
       (empty? path)
       (when (seq tree)
         [(get (first tree) id-key)])

       (= 1 (count path))
       (let [nodes (vec tree)]
         (when-let [idx (child-index nodes (first path) opts)]
           (when (< (inc idx) (count nodes))
             [(get (nodes (inc idx)) id-key)])))

       :else
       (when-let [parent (parent-node tree path opts)]
         (let [children (vec (get parent children-key))]
           (when-let [idx (child-index children (last path) opts)]
             (when (< (inc idx) (count children))
               (conj (parent-path path)
                     (get (children (inc idx)) id-key))))))))))

(defn prev-sibling-path
  "Returns the path to the previous sibling of `path` in `tree`, or `nil`."
  ([tree path] (prev-sibling-path tree path nil))
  ([tree path opts]
   (let [[id-key children-key _] (resolve-opts opts)]
     (cond
       (empty? path)
       nil

       (= 1 (count path))
       (let [nodes (vec tree)]
         (when-let [idx (child-index nodes (first path) opts)]
           (when (pos? idx)
             [(get (nodes (dec idx)) id-key)])))

       :else
       (when-let [parent (parent-node tree path opts)]
         (let [children (vec (get parent children-key))]
           (when-let [idx (child-index children (last path) opts)]
             (when (pos? idx)
               (conj (parent-path path)
                     (get (children (dec idx)) id-key))))))))))

(defn next-sibling
  "Returns the next sibling node of `path` in `tree`, or `nil`."
  ([tree path] (next-sibling tree path nil))
  ([tree path opts]
   (when-let [p (next-sibling-path tree path opts)]
     (get-node tree p opts))))

(defn prev-sibling
  "Returns the previous sibling node of `path` in `tree`, or `nil`."
  ([tree path] (prev-sibling tree path nil))
  ([tree path opts]
   (when-let [p (prev-sibling-path tree path opts)]
     (get-node tree p opts))))

(defn has-next-sibling?
  "Returns `true` if `path` has a next sibling in `tree`."
  ([tree path] (has-next-sibling? tree path nil))
  ([tree path opts]
   (boolean (some? (next-sibling tree path opts)))))

(defn has-prev-sibling?
  "Returns `true` if `path` has a previous sibling in `tree`."
  ([tree path] (has-prev-sibling? tree path nil))
  ([tree path opts]
   (boolean (some? (prev-sibling tree path opts)))))

(defn ancestor-path?
  "Returns `true` if `ancestor` is non-empty and a prefix of (or equal to) `target`."
  ([ancestor target] (ancestor-path? ancestor target nil))
  ([ancestor target opts]
   (let [[_ _ eq?] (resolve-opts opts)]
     (boolean
      (and (seq ancestor)
           (<= (count ancestor) (count target))
           (every? true? (map eq? ancestor target)))))))

(defn insert-node
  "Inserts `node` under `parent-path` in `tree` (or at root when `parent-path` is empty).
   Optional `:position` in `opts` inserts at that 0-based index when in bounds `0..count`;
   otherwise appends. Returns `tree` unchanged if `parent-path` does not exist."
  ([tree parent-path node] (insert-node tree parent-path node nil))
  ([tree parent-path node {:keys [position] :as opts}]
   (let [[_ children-key _] (resolve-opts opts)]
     (if (empty? parent-path)
       (let [v (vec (or tree []))]
         (if (and (integer? position) (<= 0 position (count v)))
           (v/insert-at v position node)
           (conj v node)))
       (if-let [idx (child-index tree (first parent-path) opts)]
         (let [v (vec tree)]
           (update-in v [idx children-key] insert-node (rest parent-path) node opts))
         tree)))))

(defn update-node
  "Applies `f` to the node at `path` in `tree`.
   Returns `tree` unchanged if `path` is empty or does not exist."
  ([tree path f] (update-node tree path f nil))
  ([tree path f opts]
   (if (empty? path)
     tree
     (if-let [idx (child-index tree (first path) opts)]
       (let [[_ children-key _] (resolve-opts opts)
             v (vec tree)]
         (if (= 1 (count path))
           (update v idx f)
           (update-in v [idx children-key] update-node (rest path) f opts)))
       tree))))

(defn remove-node
  "Removes the node at `path` from `tree`.
   Returns `tree` unchanged if `path` is empty or does not exist."
  ([tree path] (remove-node tree path nil))
  ([tree path opts]
   (if (empty? path)
     tree
     (if-let [idx (child-index tree (first path) opts)]
       (let [[_ children-key _] (resolve-opts opts)
             v (vec tree)]
         (if (= 1 (count path))
           (v/remove-at v idx)
           (update-in v [idx children-key] remove-node (rest path) opts)))
       tree))))

(defn move-node
  "Moves the node at `from-path` to `target-parent-path` (with optional `:position` in `opts`
   referring to the post-removal target children vector).
   Returns `tree` unchanged if `from-path` is missing or is an ancestor of `target-parent-path`."
  ([tree from-path target-parent-path]
   (move-node tree from-path target-parent-path nil))
  ([tree from-path target-parent-path opts]
   (if-let [node (get-node tree from-path opts)]
     (if (ancestor-path? from-path target-parent-path opts)
       tree
       (-> tree
           (remove-node from-path opts)
           (insert-node target-parent-path node opts)))
     tree)))

(defn collect-vals
  "Returns a vector of `(get node k)` across all nodes in `tree` in depth-first pre-order."
  ([tree k] (collect-vals tree k nil))
  ([tree k opts]
   (let [[_ children-key _] (resolve-opts opts)]
     (into []
           (mapcat (fn [node]
                     (cons (get node k)
                           (collect-vals (get node children-key) k opts))))
           tree))))

(defn flatten-paths
  "Returns a vector of all node ID-paths in `tree` in depth-first pre-order."
  ([tree] (flatten-paths tree nil))
  ([tree opts]
   (let [[id-key children-key _] (resolve-opts opts)
         step (fn step [nodes prefix]
                (into []
                      (mapcat (fn [node]
                                (let [p (conj prefix (get node id-key))]
                                  (cons p (step (get node children-key) p)))))
                      nodes))]
     (step tree []))))
