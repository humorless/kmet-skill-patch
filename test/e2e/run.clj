(ns e2e.run
  "Drives a real kmet against a fake model, and checks what reaches the model.

   Usage: bb e2e [kmet command]   (default: kmet)
   kmet gets its own agent directory and tmux its own server, so neither your
   settings nor your sessions are touched."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [e2e.fake-llm :as llm]))

(def root (str (fs/cwd)))
(def requests (atom []))
(def failures (atom 0))

(defn check [label ok?]
  (println (if ok? "  ok  " "  FAIL") label)
  (when-not ok? (swap! failures inc)))

(defn wait-for [what f]
  (loop [n 300]
    (or (f)
        (if (pos? n)
          (do (Thread/sleep 100) (recur (dec n)))
          (throw (ex-info (str "timed out: " what) {}))))))

(defn setup!
  "An agent directory and a project, with SETTINGS and the extension's row."
  [port settings]
  (let [dir (fs/create-temp-dir {:prefix "kmet-skill-patch"})
        agent (str (fs/create-dirs (fs/path dir "agent")))
        project (str (fs/create-dirs (fs/path dir "project")))]
    (fs/create-dirs (fs/path agent "extensions"))
    (fs/create-dirs (fs/path agent "skill-patches" "tea-pack"))
    (fs/create-sym-link (fs/path agent "extensions" "skill-patch") (fs/path root "src"))
    (spit (str agent "/patch.edn")
          (pr-str {:rows [{:id :ext/skill-patch :plugin :ext/skill-patch}]}))
    (spit (str agent "/settings.edn")
          (pr-str (merge {:provider :fake :model "fake"
                          :packages [(str root "/test/fixtures/tea-pack")]}
                         settings)))
    (spit (str agent "/models.edn")
          (pr-str {:providers {:fake {:name "Fake" :api :openai-completions :api-key "none"
                                      :base-url (str "http://127.0.0.1:" port "/v1")
                                      :default-model "fake"
                                      :models [{:id "fake" :name "Fake"}]}}}))
    {:agent agent :project project
     :patch (str agent "/skill-patches/tea-pack/tea-guide.md")}))

(defn patch! [{:keys [patch]} minutes]
  (spit patch (str "<replace>\nSteep 3 minutes.\n</replace>\n<with>\nSteep " minutes
                   " minutes.\n</with>\nPrewarm the cup.\n")))

(defn tmux [& args]
  (apply p/shell {:out :string :err :string :continue true} "tmux" "-L" "kmet-skill-patch-e2e" args))

(defn screen [] (:out (tmux "capture-pane" "-p" "-t" "e2e" "-S" "-200")))

(defn send! [text]
  (tmux "send-keys" "-t" "e2e" "-l" text)
  ;; kmet takes an Enter right after a burst for part of a paste
  (Thread/sleep 500)
  (tmux "send-keys" "-t" "e2e" "Enter"))

(defn ask!
  "Send TEXT; the text of the run's first request that ends in a ROLE message."
  [text role]
  (let [before (count @requests)]
    (send! text)
    (let [request (wait-for text #(some (fn [r] (when (= role (:role (last (:messages r)))) r))
                                        (drop before @requests)))]
      ;; let the turn settle
      (Thread/sleep 700)
      (llm/text-of (last (:messages request))))))

(defn steeps? [text minutes]
  ;; the description says "Steep 3 minutes." too, but not the rest
  (and (str/includes? text (str "Steep " minutes " minutes. See cups.md"))
       (= (not= 3 minutes) (str/includes? text "Prewarm the cup."))
       ;; a patched copy says where the skill's other files are
       (or (= 3 minutes) (str/includes? text "tea-pack/skills/tea-guide"))))

(defn check-steeps [label text minutes]
  (let [ok? (steeps? text minutes)]
    (check label ok?)
    (when-not ok? (println "    got:" (pr-str text)))))

(defn original-description?
  "Whether the last request's system prompt lists the skill as its author did."
  []
  (str/includes? (llm/text-of (first (:messages (last @requests))))
                 "<description>How to make tea. Steep 3 minutes.</description>"))

(defn check-both [label minutes]
  (check-steeps (str label ": the model reads it") (ask! "READ-SKILL" "tool") minutes)
  (check-steeps (str label ": /skill:tea-guide") (ask! "/skill:tea-guide hi" "user") minutes)
  (check (str label ": <available_skills> has the original description") (original-description?)))

(defn unused-copy!
  "A copy that some project last used a month ago."
  [agent]
  (let [path (fs/path agent "skill-patch-copies" "-old-project" "tea-pack" "tea-guide" "SKILL.md")]
    (fs/create-dirs (fs/parent path))
    (spit (str path) "old")
    (fs/set-last-modified-time path (- (System/currentTimeMillis) (* 30 24 60 60 1000)))
    path))

(defn tui [kmet port label settings]
  (println label)
  (let [{:keys [agent project patch] :as env} (setup! port settings)
        unused (unused-copy! agent)]
    (patch! env 7)
    (tmux "kill-server")
    (tmux "new-session" "-d" "-s" "e2e" "-x" "120" "-y" "50" "-c" project
          "-e" (str "KMET_CODING_AGENT_DIR=" agent) kmet)
    (try
      (wait-for "the TUI" #(str/includes? (screen) "tea-guide"))
      (Thread/sleep 1500)
      (check-both "at startup" 7)
      (check "at startup: an unused copy is gone" (not (fs/exists? unused)))
      (when-not (:eval-only settings)
        (check-steeps "at startup: the model cats it" (ask! "CAT-SKILL" "tool") 7))
      (send! "/reload")
      (wait-for "/reload" #(str/includes? (screen) "Reloaded"))
      (Thread/sleep 1500)
      (check "after /reload: /skill:tea-guide first" (steeps? (ask! "/skill:tea-guide hi" "user") 7))
      (check-both "after /reload" 7)
      (patch! env 9)
      (check-both "patch edited" 9)
      (fs/delete patch)
      (check-both "patch deleted" 3)
      (patch! env 7)
      (check-both "patch back" 7)
      (send! "/skill-patch")
      (check "/skill-patch reports it"
             (try (wait-for "report" #(str/includes? (screen) "tea-guide: applied"))
                  (catch Exception _ false)))
      (catch Exception e
        (check (ex-message e) false)
        (println (screen)))
      (finally (tmux "kill-server")))))

(defn print-mode
  "kmet v0.6.2 loads no skills with --print, whatever is patched, so this
   reports and does not count as a failure."
  [kmet port label prompt role]
  (let [{:keys [agent project] :as env} (setup! port {})
        before (count @requests)]
    (patch! env 7)
    (let [{:keys [out err]} (p/shell {:dir project :out :string :err :string :continue true
                                      :timeout 60000
                                      :extra-env {"KMET_CODING_AGENT_DIR" agent}}
                                     kmet "--print" prompt)
          sent (drop before @requests)
          request (last (filter #(= role (:role (last (:messages %)))) sent))
          ok? (and request (steeps? (llm/text-of (last (:messages request))) 7))]
      (println (if ok? "  ok  " "  known gap") label)
      (when-not ok?
        (println "    lists the skill:" (str/includes? (str (some-> sent first :messages first llm/text-of))
                                                       "tea-guide"))
        (println "    output:" (str/trim (str out err)))))))

(defn -main [& [kmet]]
  (let [kmet (or kmet "kmet")
        {:keys [port stop]} (llm/start! requests)]
    (try
      (tui kmet port "TUI, read tool" {})
      (tui kmet port "TUI, eval only" {:eval-only true})
      (println "--print")
      (print-mode kmet port "the model reads it" "READ-SKILL" "tool")
      (print-mode kmet port "/skill:tea-guide" "/skill:tea-guide hi" "user")
      (finally (stop)))
    (println (if (zero? @failures) "all passed" (str @failures " failed")))
    (System/exit (min 1 @failures))))
