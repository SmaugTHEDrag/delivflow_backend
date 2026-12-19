# Project Templates

## Status

**Implemented:** project-template controller/service/repository/entity source exists.

## Responsibilities

Project templates support:

- List
- Create
- Get
- Update
- Delete
- Duplicate
- Create a project from a template

## Important source references

- `src/main/java/com/example/delivflowbackend/projecttemplate/controller/ProjectTemplateController.java`
- `src/main/java/com/example/delivflowbackend/projecttemplate/service/ProjectTemplateService.java`
- `src/main/java/com/example/delivflowbackend/projecttemplate/repository/ProjectTemplateRepository.java`
- `src/main/java/com/example/delivflowbackend/projecttemplate/entity/ProjectTemplate.java`
- `src/test/java/com/example/delivflowbackend/projecttemplate/`

## Authorization

Template operations are workspace-scoped and must be verified against service authorization rules and the complete workspace/project role matrix.
