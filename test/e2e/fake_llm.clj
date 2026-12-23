(ns e2e.fake-llm
  "An OpenAI-compatible endpoint on localhost that records each request. Asked
   to READ-SKILL, it reads tea-guide from the location its system prompt gives,
   with whichever reader it was offered; to CAT-SKILL, with bash. Otherwise it
   answers ok."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [org.httpkit.server :as http]))

(defn text-of [{:keys [content]}]
  (if (string? content) content (str/join (map :text content))))

(defn- tool-call [{:keys [messages tools]}]
  (let [location (second (re-find #"<location>([^<]*tea-guide[^<]*)</location>"
                                  (str/join (map text-of messages))))
        by-name (into {} (map (juxt (comp :name :function) :function)) tools)
        [name argument] (cond
                          (str/includes? (text-of (last messages)) "CAT-SKILL")
                          ["bash" {:command (str "cat '" location "'")}]
                          (by-name "read")
                          ["read" {:path location}]
                          :else
                          ["eval" {(-> (by-name "eval") :parameters :required first)
                                   (str "(read " (pr-str location) ")")}])]
    {:tool_calls [{:index 0 :id (str "call_" (random-uuid)) :type "function"
                   :function {:name name :arguments (json/generate-string argument)}}]}))

(defn- answer [{:keys [messages] :as request}]
  (let [message (last messages)
        read? (and (= "user" (:role message)) (re-find #"(READ|CAT)-SKILL" (text-of message)))
        chunk (fn [delta reason]
                (str "data: "
                     (json/generate-string {:id "x" :object "chat.completion.chunk" :model "fake"
                                            :choices [{:index 0 :delta delta :finish_reason reason}]})
                     "\n\n"))]
    (str (chunk (assoc (if read? (tool-call request) {:content "ok"}) :role "assistant") nil)
         (chunk {} (if read? "tool_calls" "stop"))
         "data: [DONE]\n\n")))

(defn start!
  "Serve on a free port; each request is conj'd to REQUESTS. Returns
   {:port :stop}."
  [requests]
  (let [server (http/run-server
                (fn [{:keys [body]}]
                  (let [request (json/parse-string (slurp body) true)]
                    (swap! requests conj request)
                    {:status 200
                     :headers {"content-type" "text/event-stream"}
                     :body (answer request)}))
                {:ip "127.0.0.1" :port 0 :legacy-return-value? false})]
    {:port (http/server-port server) :stop #(http/server-stop! server)}))
