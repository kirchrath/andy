ALTER TABLE task ADD COLUMN project_id UUID;
ALTER TABLE appointment ADD COLUMN project_id UUID;
ALTER TABLE note ADD COLUMN project_id UUID;

CREATE INDEX task_project_id ON task (project_id);
CREATE INDEX appointment_project_id ON appointment (project_id);
CREATE INDEX note_project_id ON note (project_id);
