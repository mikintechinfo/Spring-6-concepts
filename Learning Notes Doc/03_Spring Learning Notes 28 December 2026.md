# Spring Learning Journal | 28-29 December 2026

Personal study notes from *Pro Spring 6* discussions. Examples consistently use `PaymentServiceImpl`.

## 1. `ApplicationContext`: what it does and how it starts

`ApplicationContext` is the main Spring container interface for retrieving beans and accessing container services. The container creates beans, resolves dependencies, and manages their lifecycle.

**Manual bootstrap:**

```java
ApplicationContext context =
    new AnnotationConfigApplicationContext(AppConfig.class);
PaymentServiceImpl service = context.getBean(PaymentServiceImpl.class);
```

**Traditional Servlet application:** `ContextLoaderListener` can initialize a root web application context when the Servlet container starts the web application.

**Spring Boot:** `SpringApplication.run(PaymentApplication.class, args)` creates and refreshes an appropriate application context. In a typical Boot MVC application, Boot also configures an embedded server and Spring MVC.

**Important:** `ApplicationContext` is an interface, not a thread or executor. A Java thread executes the initialization code.

## 2. Three ways to register Spring beans

### XML

```xml
<bean id="paymentRepository" class="com.example.PaymentRepositoryImpl"/>
<bean id="paymentService" class="com.example.PaymentServiceImpl">
    <constructor-arg ref="paymentRepository"/>
</bean>
```

Bean configuration is external to the Java class. XML remains supported, though modern Spring development focuses mainly on Java configuration and annotations.

### Component scanning

```java
@Repository
class PaymentRepositoryImpl implements PaymentRepository { /* ... */ }

@Service
class PaymentServiceImpl {
    private final PaymentRepository repository;
    PaymentServiceImpl(PaymentRepository repository) {
        this.repository = repository;
    }
}
```

`@ComponentScan` finds eligible annotated classes in configured packages.

### JavaConfig

```java
@Configuration
class AppConfig {
    @Bean
    PaymentRepository paymentRepository() {
        return new PaymentRepositoryImpl();
    }

    @Bean
    PaymentServiceImpl paymentService(PaymentRepository repository) {
        return new PaymentServiceImpl(repository);
    }
}
```

This registers ordinary Java objects without requiring Spring annotations on their classes.

### IMPORTANT LESSON: `@Bean` is not a class annotation

**Incorrect (does not compile):**

```java
@Bean
public class PaymentServiceImpl { }
```

`@Bean` is used on factory methods (and can be used as a meta-annotation), not on an ordinary class declaration. Annotate a component class with `@Component`/`@Service`, or return an instance from a `@Bean` method in a processed configuration class.

## 3. Component scanning filters

- `includeFilters` adds eligible candidates matching specific rules.
- `excludeFilters` removes matching candidates from a scan.
- `useDefaultFilters = true` (default) detects standard Spring component stereotypes.
- `useDefaultFilters = false` disables default stereotype detection, useful when you want only your custom inclusion rules.

```java
@Configuration
@ComponentScan(
    basePackages = "com.example.payment",
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = AuditServiceImpl.class
    )
)
class ScanConfig { }
```

Filter types include `ANNOTATION`, `ASSIGNABLE_TYPE`, `REGEX`, `ASPECTJ`, and `CUSTOM`.

### IMPORTANT LESSON: Scan exclusion is not a universal bean ban

Even if `AuditServiceImpl` is excluded from component scanning, a processed configuration can still register it:

```java
@Configuration
class AuditConfig {
    @Bean
    AuditServiceImpl auditService() {
        return new AuditServiceImpl();
    }
}
```

`excludeFilters` controls **component discovery**, not all registration mechanisms. This applies only if `AuditConfig` itself is loaded/processed.

## 4. Constructor injection and `@Autowired`

Since Spring Framework 4.3, **a bean with exactly one constructor does not need `@Autowired`**:

```java
@Service
class PaymentServiceImpl {
    private final PaymentRepository repository;

    PaymentServiceImpl(PaymentRepository repository) {
        this.repository = repository;
    }
}
```

Spring chooses that single constructor and resolves its parameters. If a required dependency is missing or ambiguous, bean creation fails.

With multiple constructors, `@Autowired` can explicitly identify the intended constructor. If a no-argument constructor exists and none is annotated, Spring normally uses the default constructor. Constructor selection and parameter resolution are **different problems**.

### The `ConstructorConfusion` example

```java
@Component
public class ConstructorConfusion {
    private String someValue;

    public ConstructorConfusion(String someValue) {
        this.someValue = someValue;
    }

    @Autowired
    public ConstructorConfusion(@Value("90") int someValue) {
        this.someValue = "Number: " + someValue;
    }

    @Override public String toString() { return someValue; }
}
```

- `@Autowired` identifies the `int` constructor.
- `@Value("90")` supplies the literal string `"90"`, which Spring converts to an `int`.
- Output from `toString()` is `Number: 90`.
- If `@Autowired` is removed while both one-argument constructors remain, `@Value` alone does not select a constructor; this example fails without another constructor-selection mechanism.
- If `@Autowired` moves to the `String` constructor, its parameter still needs a resolvable value or bean. Spring does **not** automatically use an empty string.

## 5. `@Value`: literal, property, or bean

`@Value` is **not** required simply because a parameter is `int`, `Integer`, `Long`, or `String`. It is one way to provide a literal or configuration value.

```java
@Value("90") int retryCount                   // literal
@Value("${payment.retry.count}") int count  // property
@Value("${payment.retry.count:3}") int count // default 3 if missing
```

If a required placeholder is absent and no default is supplied, a typical Spring Boot application fails during configuration/bean creation. It does not silently inject zero, `null`, or blank.

A registered `Integer` or `String` bean can also be injected by type without `@Value`, provided bean resolution is unambiguous. Custom objects such as `PaymentRepository` are normally injected as beans. For groups of application properties, Spring Boot's `@ConfigurationProperties` is another option.

## 6. `@Autowired`, `@Resource`, and `@Inject`

All are supported in modern Spring:

| Annotation | Package | Typical resolution |
|---|---|---|
| `@Autowired` | `org.springframework.beans.factory.annotation` | Primarily by type; qualifiers can disambiguate |
| `@Resource` | `jakarta.annotation` | Primarily by bean name (`name` attribute); supports field/setter injection |
| `@Inject` | `jakarta.inject` | Standard type-oriented injection similar to `@Autowired` |

Example:

```java
@Resource(name = "databaseRepository")
private PaymentRepository repository;
```

For required dependencies in your own Spring Boot services, **prefer constructor injection without an injection annotation when there is one constructor**. Use `@Qualifier` if multiple beans match.

## 7. IMPORTANT LESSON: Field injection uses reflection

> A private field can still be injected because Spring uses reflection to assign the resolved dependency during bean initialization, subject to JVM access/module restrictions.

```java
@Service
class PaymentServiceImpl {
    @Autowired
    private PaymentRepository repository;
}
```

Spring constructs the object first, then injects the field. No public setter is required. But **being possible does not make it preferable**.

## 8. Five drawbacks of field injection

### 8.1 Single Responsibility Principle risk

A class accumulating many injected fields (`PaymentRepository`, `EmailService`, `SMSService`, `AuditService`, `ReportService`, `FraudDetectionService`) may be doing too much. Constructor parameters make this growth more obvious. A large dependency count is a warning, not automatic proof of an SRP violation.

### 8.2 Hidden mandatory dependencies

```java
@Service
class PaymentServiceImpl {
    @Autowired private PaymentRepository repository;
    void processPayment() { repository.save(); }
}

PaymentServiceImpl service = new PaymentServiceImpl();
service.processPayment(); // repository is null; NPE
```

Plain `new` does not trigger Spring field injection. Constructor injection forces callers to supply required dependencies at construction time (and `Objects.requireNonNull` can reject an explicitly supplied null).

### 8.3 Coupling to Spring's injection mechanism

`@Autowired` imports a Spring API, and direct construction leaves the field uninjected. A plain Java class with constructor parameters can be instantiated independently of Spring. Note: constructor injection alone does not eliminate all Spring coupling if the class still uses `@Service` or other Spring annotations.

### 8.4 `final` fields

A blank `final` field must be initialized in a constructor or initializer, not later through normal field injection. Constructor injection supports:

```java
private final PaymentRepository repository;

PaymentServiceImpl(PaymentRepository repository) {
    this.repository = Objects.requireNonNull(repository);
}
```

`final` prevents reassignment of the reference, but does not automatically make the repository object immutable or thread-safe.

### 8.5 Unit-testing difficulty

Field-injected services are harder to instantiate with test doubles. Constructor injection makes unit tests straightforward:

```java
PaymentRepository repository = Mockito.mock(PaymentRepository.class);
PaymentServiceImpl service = new PaymentServiceImpl(repository);
service.processPayment();
Mockito.verify(repository).save();
```

This needs no Spring `ApplicationContext`. An integration test using `@SpringBootTest` may reasonably use field `@Autowired` to access a bean because it intentionally starts Spring. Configuration classes can also use field injection, although constructor/method injection may remain clearer.

**Main rule:** For required application dependencies, prefer constructor injection. Field injection creates the object first and supplies dependencies afterward; constructor injection supplies them during construction.

## 9. Lombok and `@RequiredArgsConstructor`

```java
@Service
@RequiredArgsConstructor
class PaymentServiceImpl {
    private final PaymentRepository repository;
}
```

Lombok generates a constructor for uninitialized `final` fields and relevant `@NonNull` fields. Spring sees the generated constructor and resolves its dependencies. Lombok does not create the beans itself.

## 10. Maven multi-module lesson from the build error

Your study project had a parent `Spring-6-concepts` and child modules `1_SpringBeanCreation` and `1_SpringBeanCreation_boot`. The Boot module depended on the first child module. A Maven error showed a `401 Unauthorized` response from `https://repo.spring.io/libs-snapshot` while resolving your own parent POM `com.spring6:Spring-6-concepts:pom:6.0-SNAPSHOT`.

Building from the root succeeded:

```bash
cd Spring-6-concepts
mvn clean install
```

**Correct lesson:** Prefer a root/reactor build when sibling modules depend on each other; it is **not** necessary to build from the parent every time. To build the Boot module plus required reactor dependencies from the root:

```bash
mvn -pl 1_SpringBeanCreation_boot -am clean install
```

A child-only build can also work if its parent and dependencies are already resolvable locally/remotely.

## Quick revision checklist

- [ ] Explain `ApplicationContext` vs `SpringApplication.run()`.
- [ ] Explain why `@Bean` cannot annotate an ordinary class.
- [ ] Distinguish component scanning from `@Bean` registration.
- [ ] Explain why a single constructor needs no `@Autowired`.
- [ ] Explain why `@Value` is not constructor selection.
- [ ] Explain why missing configuration does not automatically become blank.
- [ ] Explain how Spring injects a private field through reflection.
- [ ] Name all five field-injection drawbacks.
- [ ] Write a plain JUnit/Mockito unit test without Spring.
- [ ] Explain why Maven's `-pl ... -am` is useful for multi-module builds.

---
These notes are a study synthesis of our discussions, with small clarifications for technical accuracy.
