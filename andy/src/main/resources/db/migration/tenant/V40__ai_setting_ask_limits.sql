-- Limits of the questions to Andy: how many tool calls the AI may make for one question and how many hits one search returns.
ALTER TABLE ai_setting ADD COLUMN ask_max_tool_calls INT NOT NULL DEFAULT 6;
ALTER TABLE ai_setting ADD COLUMN ask_max_results INT NOT NULL DEFAULT 20;
