# dbunit-plus

Simple library adding a lot of new features to the [DbUnit](https://www.dbunit.org) library:

- Annotation-driven configuration (`@DbUnitDataSet`, `@DbUnitInit`, `@DbUnitSetup`, ...).
- JUnit 4 integration (rule and runner).
- JUnit Jupiter (JUnit 5) integration (extension).
- JSON, YAML and CSV datasets (in addition to the DbUnit flat XML format).
- Programmatic datasets, using a fluent Java builder.
- Value replacements (e.g. `[NULL]`, `NOW()`) in datasets.
- Automatic disabling of foreign keys during setup/teardown operations.
- Integration with Spring (`TestExecutionListener` and Spring `EmbeddedDatabase`).
- Integration with Liquibase.

## Installation

```xml
<dependency>
  <groupId>com.github.mjeanroy</groupId>
  <artifactId>dbunit-plus</artifactId>
  <version>[VERSION]</version>
  <scope>test</scope>
</dependency>
```

**Important**: DbUnit itself is **not** pulled transitively, so you must add it to your project:

```xml
<dependency>
  <groupId>org.dbunit</groupId>
  <artifactId>dbunit</artifactId>
  <version>[DBUNIT_VERSION]</version>
  <scope>test</scope>
</dependency>
```

All other integrations are optional: add the library you need to your classpath and dbunit-plus will detect it:

| Feature                       | Dependency                                                                                 |
|-------------------------------|--------------------------------------------------------------------------------------------|
| JUnit 4 rule / runner         | `junit:junit`                                                                              |
| JUnit Jupiter extension       | `org.junit.jupiter:junit-jupiter`                                                          |
| JSON datasets                 | Jackson 3, Jackson 2, Gson or Jackson 1 (detected in this order)                           |
| YAML datasets                 | Jackson 3 YAML, Jackson 2 YAML (`jackson-dataformat-yaml`) or SnakeYAML (in this order)    |
| Spring integration            | `spring-test`, `spring-jdbc` (and `spring-context`)                                        |
| Liquibase integration         | `org.liquibase:liquibase-core`                                                             |
| Logging                       | SLF4J or Log4j 2 (detected in this order, nothing is logged otherwise)                     |

Do not forget the JDBC driver of your database.

**Java version**: version 2.X.X requires Java 8 (or more). If you can't upgrade to Java 8, use version 1.X.X (Java 7):
no new features will be added to 1.X.X releases, only bug fixes may be backported.

## Quick start

Datasets and the database are configured using annotations on the test class (and, optionally, on test methods):

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.integration.junit4.DbUnitRule;
import org.junit.Rule;
import org.junit.Test;

@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
@DbUnitInit(sql = "/sql/schema.sql")
@DbUnitDataSet("/dataset")
public class MyRepositoryTest {

  @Rule
  public DbUnitRule rule = new DbUnitRule();

  @Test
  public void testFindAll() {
    // All dataset files in the /dataset classpath directory have been loaded.
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  public void testFindUsers() {
    // Only /dataset/01-users.xml has been loaded: the method annotation replaces the class annotation.
  }
}
```

Before each test, this:

1. Runs the SQL script `/sql/schema.sql`.
2. Loads the dataset and runs the setup operation (`CLEAN_INSERT` by default).

After each test, the tear down operation (`NONE` by default) is executed.

### Available annotations

| Annotation            | Target           | Description                                                                                                                         |
|-----------------------|------------------|-------------------------------------------------------------------------------------------------------------------------------------|
| `@DbUnitConnection`   | class            | JDBC connection used when no connection factory / `DataSource` is given to the rule, runner or extension.                           |
| `@DbUnitDataSet`      | class, method    | Dataset files (or directories) to load, and/or dataset providers.                                                                   |
| `@DbUnitInit`         | class            | SQL scripts to execute before loading the dataset (e.g. to create the schema).                                                      |
| `@DbUnitLiquibase`    | class            | Liquibase change logs to execute before loading the dataset.                                                                        |
| `@DbUnitSetup`        | class, method    | DbUnit operation executed before each test (default: `CLEAN_INSERT`).                                                               |
| `@DbUnitTearDown`     | class, method    | DbUnit operation executed after each test (default: `NONE`).                                                                        |
| `@DbUnitReplacements` | class            | Replacements applied to dataset values (e.g. `[NULL]` to `null`).                                                                   |
| `@DbUnitConfig`       | class, method    | DbUnit configuration (`DatabaseConfig` properties, schema, foreign key managers, ...).                                              |
| `@DbUnitTest`         | class            | Meta-annotation with sensible defaults (see [below](#dbunittest-meta-annotation)).                                                  |

Annotations are inherited: they can be defined on a superclass, on an interface, on an enclosing class (for JUnit
Jupiter `@Nested` tests), or on your own meta-annotations.

Available setup / tear down operations (`DbUnitOperation`): `NONE`, `CLEAN_INSERT`, `INSERT`, `UPDATE`, `REFRESH`,
`DELETE`, `DELETE_ALL` and `TRUNCATE_TABLE`. Note that these operations are executed only if a dataset is defined
for the test.

**Notes on the test lifecycle**:

- Initialization scripts (`@DbUnitInit`) and Liquibase change logs (`@DbUnitLiquibase`) are executed **before each
  test** with the JUnit 4 rule / runner and with the Spring test execution listener, but only **once per test class**
  with the JUnit Jupiter extension. Scripts should therefore be idempotent (e.g. `DROP TABLE IF EXISTS` followed by
  `CREATE TABLE`).
- `CLEAN_INSERT` only deletes rows of tables **present in the dataset**. If the database is not re-created between
  tests (JUnit Jupiter, Spring, `@ClassRule`, ...) and a test uses a smaller dataset, rows inserted by a previous test
  may remain and break foreign key constraints. Use a tear down operation such as `@DbUnitTearDown(DbUnitOperation.DELETE_ALL)`
  to clean the database after each test (or disable foreign keys, see [Foreign keys](#foreign-keys)).

## Database connection

The database connection can be configured with the `@DbUnitConnection` annotation (as in the example above). The JDBC
driver is detected from the connection URL (MySQL, MariaDB, PostgreSQL, Oracle, MS SQL Server, H2 and HSQLDB are
supported), or can be set explicitly with the `driver` attribute.

Values may contain `${name}` placeholders, resolved from system properties or environment variables (system properties
take precedence):

```java
@DbUnitConnection(url = "${DB_URL}", user = "${DB_USER}", password = "${DB_PASSWORD}")
```

Alternatively, the JUnit 4 rule and the JUnit Jupiter extension accept the connection configuration as a constructor
argument:

- A `JdbcConfiguration`: `new DbUnitRule(JdbcConfiguration.newJdbcConfiguration(url, user, password))`.
- A `javax.sql.DataSource`: `new DbUnitRule(dataSource)`.
- A `JdbcConnectionFactory` (for instance, extending `AbstractJdbcConnectionFactory`).

## JUnit 4

### Rule

See the [quick start](#quick-start) example above: the `DbUnitRule` must be declared with the `@Rule` annotation.

### Runner

If you prefer to use a JUnit runner instead of a JUnit rule (the database connection must then be configured with
`@DbUnitConnection`):

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.integration.junit4.DbUnitJunitRunner;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(DbUnitJunitRunner.class)
@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
@DbUnitInit(sql = "/sql/schema.sql")
@DbUnitDataSet("/dataset")
public class MyRepositoryTest {

  @Test
  public void testFindAll() {
    // Query against dataSet.
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  public void testFindUsers() {
    // Query against dataSet.
    // DataSet is defined for this method.
  }
}
```

The same annotations can be used with the JUnit runner and the JUnit rule.

## JUnit Jupiter (JUnit 5)

Use the `DbUnitExtension`:

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.operation.DbUnitOperation;
import com.github.mjeanroy.dbunit.integration.jupiter.DbUnitExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.sql.Connection;

@ExtendWith(DbUnitExtension.class)
@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
@DbUnitInit(sql = "/sql/schema.sql")
@DbUnitDataSet("/dataset")
@DbUnitTearDown(DbUnitOperation.DELETE_ALL)
class MyRepositoryTest {

  @Test
  void testFindAll(Connection connection) throws Exception {
    try (Connection c = connection) {
      // Query against dataSet.
    }
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  void testFindUsers() {
    // Query against dataSet.
    // DataSet is defined for this method.
  }
}
```

Note that:

- `java.sql.Connection` parameters can be injected in test (and lifecycle) methods: a new connection is created for
  each parameter, and the test is responsible for closing it.
- The extension can also be registered with `@RegisterExtension`, to give the connection configuration explicitly:

```java
@RegisterExtension
static DbUnitExtension dbUnit = new DbUnitExtension(
  JdbcConfiguration.newJdbcConfiguration("jdbc:hsqldb:mem:testdb", "SA", "")
);
```

## Datasets

### Locations

Dataset paths (and SQL scripts, Liquibase change logs) are classpath resources by default. The following prefixes are
also supported:

- `classpath:` to load from the classpath (default).
- `file:` to load from the file system.
- `http:` / `https:` to load from a URL.

A path can be a file or a directory: in that case, all files of the directory are loaded (sorted by path, so you can
prefix files with a number, e.g. `01-users.xml`, `02-movies.json`, to control the insertion order). All files of the
directory must be supported dataset files.

Several datasets can be given (`@DbUnitDataSet({"/dataset/users.xml", "/dataset/movies.json"})`): they are merged in the
declared order.

### Formats

The dataset format is detected using the file extension:

- `.xml`: DbUnit flat XML dataset (with column sensing enabled).
- `.json`: JSON dataset.
- `.yml` / `.yaml`: YAML dataset.
- `.csv`: DbUnit CSV dataset.

Flat XML dataset (`01-users.xml`):

```xml
<?xml version="1.0" encoding="UTF-8"?>
<dataset>
  <users id="1" name="John Doe" />
  <users id="2" name="Jane Doe" />
</dataset>
```

JSON dataset (requires Jackson or Gson on the classpath):

```json
{
  "users": [
    { "id": 1, "name": "John Doe" },
    { "id": 2, "name": "Jane Doe" }
  ],

  "movies": [
    { "id": 1, "title": "Star Wars" }
  ]
}
```

YAML dataset (requires Jackson YAML or SnakeYAML on the classpath):

```yaml
users:
  - id: 1
    name: "John Doe"
  - id: 2
    name: "Jane Doe"

movies:
  - id: 1
    title: "Star Wars"
```

With JSON and YAML datasets, rows of the same table may define different columns: missing columns are set to `null`.

CSV datasets use the DbUnit CSV format: a directory containing a `table-ordering.txt` file (listing table names, one
per line, in insertion order) and a `<table>.csv` file for each table. Give the directory itself
(e.g. `@DbUnitDataSet("/dataset/csv")`). Note that the directory must be available on the file system (i.e. not
packaged in a JAR file).

### Inheritance

By default, a dataset defined on a test method **replaces** the dataset defined on the class. Use `inherit = true` to
merge it with the dataset of the parent scope instead (the test class for a method, the superclass / enclosing class
for a class):

```java
@Test
@DbUnitDataSet(value = "/dataset/extra-users.xml", inherit = true)
public void testFindAll() {
}
```

### Programmatic datasets

Datasets can also be built in Java, using a `DataSetProvider` (it must have a public no-argument constructor) and the
`DataSetBuilder` DSL:

```java
import static com.github.mjeanroy.dbunit.core.dataset.DataSetBuilder.builder;
import static com.github.mjeanroy.dbunit.core.dataset.DataSetBuilder.column;
import static com.github.mjeanroy.dbunit.core.dataset.DataSetBuilder.row;
import static com.github.mjeanroy.dbunit.core.dataset.DataSetBuilder.table;

@DbUnitDataSet(providers = MyRepositoryTest.UsersProvider.class)
class MyRepositoryTest {

  // ...

  public static class UsersProvider implements DataSetProvider {
    @Override
    public IDataSet get() throws Exception {
      return builder()
        .addTable(table("users",
          row(column("id", 1), column("name", "John Doe")),
          row(column("id", 2), column("name", "Jane Doe"))
        ))
        .build();
    }
  }
}
```

Rows can also be created from a `Map` (`row(map)`) or from an object (`rowFromObject(user)`: field names are converted to
snake case). Values that are not supported out of the box can be serialized as JSON using `jsonColumn(name, value)`.

Providers can also be registered globally using the Java `ServiceLoader` mechanism (in
`META-INF/services/com.github.mjeanroy.dbunit.core.dataset.DataSetProvider`): use `useServiceLoader = false` to disable
this lookup.

## Replacements

Replacements are applied to dataset values before they are inserted: each value that is exactly equal to a replacement
key is replaced with the associated value.

```java
@DbUnitReplacements(providers = {
  NullValueReplacementsProvider.class,  // "[NULL]" or "[null]" => null
  NowValueReplacementsProvider.class,   // "NOW()" or "now()" => current date
})
class MyRepositoryTest {
}
```

Built-in providers are `NullValueReplacementsProvider`, `NowValueReplacementsProvider`,
`CurrentTimestampValueReplacementsProvider` (`CURRENT_TIMESTAMP`) and `CurrentTimeValueReplacementsProvider`
(`CURRENT_TIME`). You can implement your own `ReplacementsProvider`:

```java
public class MyReplacementsProvider implements ReplacementsProvider {
  @Override
  public Replacements create() {
    return Replacements.builder()
      .put("[ADMIN_ID]", 1)
      .build();
  }
}
```

## `@DbUnitTest` meta-annotation

`@DbUnitTest` is a shortcut for:

- `@DbUnitDataSet(value = "/dataset", inherit = true)`: all dataset files in the `/dataset` classpath directory.
- `@DbUnitSetup(DbUnitOperation.CLEAN_INSERT)`.
- `@DbUnitTearDown(DbUnitOperation.TRUNCATE_TABLE)`.
- `@DbUnitReplacements` with all built-in replacement providers.

```java
@ExtendWith(DbUnitExtension.class)
@DbUnitTest
@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
@DbUnitInit(sql = "/sql/schema.sql")
class MyRepositoryTest {
}
```

## Configuration

DbUnit configuration (see [DbUnit properties](https://www.dbunit.org/properties.html)) can be customized with
`@DbUnitConfig`:

```java
@DbUnitConfig(
  batchedStatements = true,
  fkManagers = AutoDetectForeignKeyManager.class,
  value = MyRepositoryTest.CustomConfig.class
)
class MyRepositoryTest {

  public static class CustomConfig implements DbUnitConfigInterceptor {
    @Override
    public void applyConfiguration(DatabaseConfig config) {
      config.setProperty(DatabaseConfig.PROPERTY_ESCAPE_PATTERN, "\"?\"");
    }
  }
}
```

Available attributes are `schema`, `caseSensitiveTableNames`, `qualifiedTableNames`, `batchedStatements`,
`allowEmptyFields`, `datatypeWarning`, `fetchSize`, `batchSize`, `datatypeFactory`, `metadataHandler`, `fkManagers` and
`value` (custom interceptors, applied after the other attributes). When used on a method, the annotation **replaces**
the class configuration (it is not merged).

By default, the DbUnit `IDataTypeFactory` is detected from the database (MySQL / MariaDB, PostgreSQL, Oracle, H2,
MS SQL Server and HSQLDB).

### Foreign keys

Foreign keys can be disabled before setup / tear down operations (and re-enabled after) using `fkManagers`:

```java
@DbUnitConfig(fkManagers = AutoDetectForeignKeyManager.class)
```

`AutoDetectForeignKeyManager` detects the database from the connection URL. Database specific implementations are also
available: `MySQLForeignKeyManager`, `MariaDBForeignKeyManager`, `PostgresForeignKeyManager`, `MsSQLForeignKeyManager`,
`OracleForeignKeyManager`, `H2ForeignKeyManager`, `HsqldbForeignKeyManager` and `InformationSchemaForeignKeyManager`.

## Spring

### Test execution listener

To run DbUnit with the Spring TestContext framework, use the `DbUnitTestExecutionListener`: the connection is created
from the `DataSource` bean of the application context (there must be exactly one).

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.operation.DbUnitOperation;
import com.github.mjeanroy.dbunit.integration.spring.DbUnitTestExecutionListener;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

@RunWith(SpringJUnit4ClassRunner.class)
@ContextConfiguration(classes = TestSpringConfiguration.class)
@TestExecutionListeners({
  DependencyInjectionTestExecutionListener.class,
  DbUnitTestExecutionListener.class
})
@DbUnitDataSet("/dataset")
@DbUnitTearDown(DbUnitOperation.DELETE_ALL)
public class MyRepositoryTest {

  @Test
  public void testFindAll() {
    // Query against dataSet.
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  public void testFindUsers() {
    // Query against dataSet.
    // DataSet is defined for this method.
  }
}
```

Instead of listing the listeners, you can use the `@DbUnitSpring` meta-annotation, which registers
`DirtiesContextTestExecutionListener`, `DependencyInjectionTestExecutionListener`, `TransactionalTestExecutionListener`
and `DbUnitTestExecutionListener` (note that the application context is then marked as dirty after the test class).
It works with JUnit 4 and JUnit Jupiter:

```java
@SpringJUnitConfig(TestSpringConfiguration.class)
@DbUnitSpring
@DbUnitDataSet("/dataset")
class MyRepositoryTest {

  @Autowired
  private DataSource dataSource;

  @Test
  void testFindAll() {
    // Query against dataSet.
  }
}
```

The `TransactionalDbUnitTestExecutionListener` can also be used to combine `TransactionalTestExecutionListener` and
`DbUnitTestExecutionListener`, with the DbUnit listener running inside the transactional listener (i.e. after it for
"before" callbacks, and before it for "after" callbacks).

### Working with `EmbeddedDatabase`

Spring provides an `EmbeddedDatabase` implementation (using `HSQL`, `H2` or `DERBY`). This library provides JUnit 4
rules and JUnit Jupiter extensions to start / stop an embedded database.

With JUnit 4, use the `EmbeddedDatabaseRule` (here as a class rule, to start the database once for all tests):

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.operation.DbUnitOperation;
import com.github.mjeanroy.dbunit.integration.junit4.DbUnitRule;
import com.github.mjeanroy.dbunit.integration.spring.junit4.EmbeddedDatabaseRule;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;

@DbUnitDataSet("/dataset")
@DbUnitTearDown(DbUnitOperation.DELETE_ALL)
public class MyRepositoryTest {

  @ClassRule
  public static EmbeddedDatabaseRule dbRule = new EmbeddedDatabaseRule(
    new EmbeddedDatabaseBuilder()
      .generateUniqueName(true)
      .addScript("classpath:/sql/schema.sql")
      .build()
  );

  @Rule
  public DbUnitRule dbUnitRule = new DbUnitRule(dbRule.getDb());

  @Test
  public void testFindAll() {
    // Query against dataSet.
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  public void testFindUsers() {
    // Query against dataSet.
    // DataSet is defined for this method.
  }
}
```

You can also use a single rule wrapping both the Spring `EmbeddedDatabase` and DbUnit. The embedded database can be
configured with the `@EmbeddedDatabaseConfiguration` annotation (by default, an HSQL database is used):

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.integration.spring.EmbeddedDatabaseConfiguration;
import com.github.mjeanroy.dbunit.integration.spring.junit4.DbUnitEmbeddedDatabaseRule;
import org.junit.Rule;
import org.junit.Test;

@EmbeddedDatabaseConfiguration(generateUniqueName = true, scripts = "classpath:/sql/schema.sql")
@DbUnitDataSet("/dataset")
public class MyRepositoryTest {

  @Rule
  public DbUnitEmbeddedDatabaseRule dbRule = new DbUnitEmbeddedDatabaseRule();

  @Test
  public void testFindAll() {
    // Query against dataSet, using dbRule.getDb() or dbRule.getConnection().
  }

  @Test
  @DbUnitDataSet("/dataset/01-users.xml")
  public void testFindUsers() {
    // Query against dataSet.
    // DataSet is defined for this method.
  }
}
```

Note that when used as a `@Rule`, a new embedded database is created for each test; use `@ClassRule` to share it
between all tests of the class.

With JUnit Jupiter, use `EmbeddedDatabaseExtension` (embedded database only, can be combined with `DbUnitExtension`)
or `DbUnitEmbeddedDatabaseExtension` (embedded database and DbUnit). The `EmbeddedDatabase` (and a `Connection`) can
be injected in test methods:

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.operation.DbUnitOperation;
import com.github.mjeanroy.dbunit.integration.spring.EmbeddedDatabaseConfiguration;
import com.github.mjeanroy.dbunit.integration.spring.jupiter.DbUnitEmbeddedDatabaseExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;

@ExtendWith(DbUnitEmbeddedDatabaseExtension.class)
@EmbeddedDatabaseConfiguration(generateUniqueName = true, scripts = "classpath:/sql/schema.sql")
@DbUnitDataSet("/dataset")
@DbUnitTearDown(DbUnitOperation.DELETE_ALL)
class MyRepositoryTest {

  @Test
  void testFindAll(EmbeddedDatabase db) {
    // Query against dataSet.
  }
}
```

**Important**: an `EmbeddedDatabase` given to a rule or an extension is shut down by it once it is done, so it must not
be shared between several rules / extensions.

## Liquibase integration

Liquibase is a tool to apply database migrations, defined in change log files. DbUnit can run Liquibase update before
loading the dataset using the `@DbUnitLiquibase` annotation:

```java
package com.github.mjeanroy.repository;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitLiquibase;
import com.github.mjeanroy.dbunit.integration.junit4.DbUnitRule;
import org.junit.Rule;
import org.junit.Test;

@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
@DbUnitLiquibase("/liquibase/changelog.xml")
@DbUnitDataSet("/dataset")
public class MyRepositoryTest {

  @Rule
  public DbUnitRule rule = new DbUnitRule();

  @Test
  public void testFindAll() {
    // Query against dataSet.
  }
}
```

**Important**:

- Liquibase change logs are executed after `@DbUnitInit` SQL scripts (if any).
- Liquibase runs migrations with the `dbunit` and `test` contexts (this allows you to skip some change sets in unit tests).
- Change logs must be available on the file system (i.e. not packaged in a JAR file).

## Logging

dbunit-plus logs using SLF4J or Log4j 2 if available on the classpath (in this order). A custom logger can also be
provided by implementing `com.github.mjeanroy.dbunit.loggers.LoggerProvider` and registering it using the Java
`ServiceLoader` mechanism.

## License

MIT License (MIT)
