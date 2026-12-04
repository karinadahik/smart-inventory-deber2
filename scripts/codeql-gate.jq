def security_score:
  .properties["security-severity"] // "0" | tonumber;

length > 0 and all(.[];
  (.runs | length) > 0 and all(.runs[];
    . as $run | all(.results[]?;
      (.ruleId // .rule.id // "") as $id |
      [($run.tool.driver.rules[]?, $run.tool.extensions[]?.rules[]?) | select(.id == $id)] as $rules |
      (.level // $rules[0].defaultConfiguration.level // "") != "error" and
      ([$rules[] | security_score] | max // 0) < 7)))
