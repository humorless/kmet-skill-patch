(ns kmet-skill-patch.core
  "skill-patch for kmet: applies your patch files to other people's skills."
  (:require [clojure.string :as str]
            [kmet-skill-patch.skills :as skills]
            [kmet.extension :as ext]
            [kmet.srce.core :as srce]))

(defn- report []
  (skills/sync!)
  (if-let [results (seq (skills/results))]
    (str/join "\n" (for [{:keys [skill file status detail]} results]
                     (str skill ": " (name status) (when detail (str ", " detail)) "  \n  " file)))
    (str "No patch applies. Looked in:\n" (str/join "\n" (skills/patch-dirs)))))

(defn- init [api]
  (skills/prune-copies!)
  ;; before /skill:name expands
  (ext/on-input api (fn [_] (skills/sync!) nil))
  ;; before the model can read a skill
  (ext/on-before-agent-start api
                             (fn [{:keys [system-prompt]}]
                               (skills/sync!)
                               {:system-prompt (skills/fix-locations system-prompt)}))
  (ext/register-command! api
                         {:name "skill-patch"
                          :description "List your skill patches and whether they applied"
                          :handler (fn [_ctx _args]
                                     (ext/ui-chat-info api "skill-patch" (report)))})
  nil)

(defn shutdown [_api]
  (skills/restore!))

(srce/defplugin plugin
  {:name :ext/skill-patch
   :inject {:skills nil :commands nil}
   :apply (fn [_ctx api] (init api))})
