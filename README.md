# wardrobe.team

Spring Boot model layer for employee records and uniform distribution.

| Package | Models |
| --- | --- |
| `team.wardrobe.employee.model` | Department, Employee |
| `team.wardrobe.employee.enums` | EmployeeStatus |
| `team.wardrobe.uniform.model` | UniformType, DepartmentUniformAllocation, EmployeeUniformAssignment |

A department allocation records how many items of one uniform type an employee in that department is entitled to. An assignment records the size, quantity, and issue date for an actual distribution. Its optional return date applies to the entire assignment. Record separately issued or independently returnable items as separate assignments.

Run `mvn test` with Maven and JDK 17 or later. Tests create a temporary H2 database. The project includes the MySQL driver for the application database.

## Staff intake

Start the application with `mvn spring-boot:run` against a configured application database and open `/intake`. Spring Security requires sign-in. Configure the staff account with `SPRING_SECURITY_USER_NAME` and `SPRING_SECURITY_USER_PASSWORD`. The form uses existing employee records and active uniform types. Look up an EID (including leading zeros), record the drop-off, then mark the request complete in the queue.

## Wardrobe operations

Open `/staff` to create departments, uniform types and employees, set department allotments, and look up an employee's issued uniforms. Each return applies to a whole issue. Open `/staff/orders` to enter Cintas order lines and update the cumulative quantity received per line. Lines for the same order share a reference.

## Railway

Deploy the repository's Dockerfile with a dedicated MySQL service. Set `SPRING_DATASOURCE_URL` to a JDBC MySQL URL for the private database, and set `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` from the database service. For this initial dedicated database set `SPRING_JPA_HIBERNATE_DDL_AUTO=update` to initialize the tables. Configure persistent staff credentials as described above. The app listens on Railway's assigned `PORT`.
