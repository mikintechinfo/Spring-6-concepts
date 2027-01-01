# Spring Learning Notes: 28–29 December 2026

*Personal revision notes from our Pro Spring 6 discussions. The examples use `PaymentService`, `PaymentRepository`, and `PaymentValidator` consistently.*

## 1. `ApplicationContext` and bootstrapping

`ApplicationContext` is the principal interface for accessing the Spring IoC container. **Bootstrapping** means creating and initializing the context so it can register bean definitions, construct beans, resolve dependencies, and manage their lifecycle.

### Manual Spring

```java
ApplicationContext context =
    new AnnotationConfigApplicationContext(AppConfig.class);
PaymentService service = context.getBean(PaymentService.class);
```

### Traditional web applications

`ContextLoaderListener` can initialize a root web application context when the Servlet container starts a web application. Spring MVC's `DispatcherServlet` may have a child context.

### Spring Boot

```java
ConfigurableApplicationContext context =
    SpringApplication.run(PaymentApplication.class, args);
```

Spring Boot performs the bootstrapping. For ordinary services, prefer constructor injection rather than repeatedly calling `getBean()`.

## 2. Bean registration: XML, component annotations, and JavaConfig

Three approaches can register beans in the same container:

- **XML:** `<bean id="paymentService" class="..."/>` configures classes externally.
- **Component scanning:** `@Component`, `@Service`, `@Repository`, and `@Configuration` mark candidate classes.
- **JavaConfig:** `@Configuration` classes contain `@Bean` factory methods.

```java
@Configuration
class PaymentConfig {
    @Bean
    PaymentService paymentService(PaymentRepository repository) {
        return new PaymentService(repository);
    }
}
```

### IMPORTANT: `@Bean` is not for ordinary class declarations

```java
// WRONG: compilation error
@Bean
public class PaymentService { }
```

Use `@Service` on the class, or `@Bean` on a factory method. The returned object is registered as a Spring bean.

## 3. Component scanning and filters

`@ComponentScan` finds eligible component classes in the selected package and subpackages. It does **not** directly scan arbitrary `@Bean` methods; Spring processes `@Bean` methods after their configuration classes have been registered.

- `includeFilters`: additional matching classes become eligible.
- `excludeFilters`: matching classes are excluded from that scan.
- `useDefaultFilters = false`: disables normal stereotype detection, useful when selecting only custom matches.

```java
@Configuration
@ComponentScan(
    basePackages = "com.example.payment",
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = AuditService.class
    )
)
class ScanConfig { }
```

### IMPORTANT: An exclusion is not a universal ban

Even when `AuditService` is excluded from component scanning, a separately registered configuration class can still declare it:

```java
@Bean
AuditService auditService() {
    return new AuditService();
}
```

The exclusion affects **discovery by that scan**, not all bean registration mechanisms.

## 4. Constructor injection and `@Autowired`

Since Spring 4.3, a Spring bean with **one constructor** does not require `@Autowired`:

```java
@Service
class PaymentService {
    private final PaymentRepository repository;

    PaymentService(PaymentRepository repository) {
        this.repository = repository;
    }
}
```

Spring still needs to resolve `PaymentRepository`. With multiple constructors, `@Autowired` can select the intended constructor. If there is an unannotated no-argument constructor, Spring normally uses it.

### `ConstructorConfusion` example

```java
@Component
class ConstructorConfusion {
    private final String value;

    ConstructorConfusion(String value) { this.value = value; }

    @Autowired
    ConstructorConfusion(@Value("90") int value) {
        this.value = "Number: " + value;
    }
}
```

`@Autowired` identifies the constructor. `@Value("90")` supplies a literal, converted to `int`. Removing `@Autowired` while leaving two single-argument constructors does **not** make `@Value` select the `int` constructor.

### `@Value` and missing configuration

```java
@Value("90") int n                     // literal
@Value("${payment.retry.count}") int n // configuration property
@Value("${payment.retry.count:3}") int n // fallback when missing
```

A missing required placeholder normally causes initialization failure; Spring does not silently inject zero or blank. `String`, `Integer`, `Long`, and custom classes can also be resolved as beans without `@Value` when suitable beans exist.

## 5. `@Autowired`, `@Resource`, and `@Inject`

| Annotation | Package | Main idea |
|---|---|---|
| `@Autowired` | Spring | Type-oriented dependency resolution, supports qualifiers |
| `@Resource` | `jakarta.annotation` | Name-oriented field or setter injection; e.g. `@Resource(name="databaseRepository")` |
| `@Inject` | `jakarta.inject` | Standard injection similar to `@Autowired` |

All are supported by modern Spring. For a required dependency in a service, a single constructor without an injection annotation is generally the clearest option.

## 6. IMPORTANT: Field injection uses reflection

```java
@Service
class PaymentService {
    @Autowired
    private PaymentRepository repository;
}
```

Spring creates the object and then uses reflection to assign the private field. A public setter is unnecessary. Reflection remains subject to Java module-access rules.

### Why field injection is discouraged

1. **SRP risk:** many hidden fields can disguise excessive responsibilities; a long constructor makes them visible.
2. **Hidden dependencies:** `new PaymentService()` can construct an object with `repository == null`.
3. **Spring coupling:** `@Autowired` depends on Spring-specific injection support. A plain constructor-injected Java class can be instantiated without Spring.
4. **No blank `final` field injection:** required `final` references should be assigned during construction.
5. **Harder unit testing:** mocks must be inserted by reflection or an injection mechanism instead of passed directly.

Preferred:

```java
class PaymentService {
    private final PaymentRepository repository;

    PaymentService(PaymentRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }
}
```

Field injection can be convenient in Spring integration tests (`@SpringBootTest`) and configuration classes, where Spring integration is intentional. `final` prevents reference reassignment but does not automatically make the referenced object thread-safe.

### Lombok

```java
@Service
@RequiredArgsConstructor
class PaymentService {
    private final PaymentRepository repository;
}
```

Lombok generates the constructor; Spring resolves the bean. Lombok does not create Spring beans.

## 7. Singleton depends on prototype: the problem

```java
@Component
@Scope("prototype")
class PaymentValidator { }

@Service
class PaymentService {
    private final PaymentValidator validator;
    PaymentService(PaymentValidator validator) {
        this.validator = validator;
    }
}
```

Although `PaymentValidator` is prototype-scoped, it is injected **once** when the singleton `PaymentService` is constructed. The singleton keeps that same reference. Prototype scope means **a new instance for each container request**, not each use of an already-injected reference.

## 8. Lookup Method Injection (`@Lookup`)

```java
@Service
abstract class PaymentService {
    private final PaymentRepository repository;

    PaymentService(PaymentRepository repository) {
        this.repository = repository;
    }

    @Lookup("paymentValidator")
    protected abstract PaymentValidator getValidator();

    void processPayment() {
        PaymentValidator validator = getValidator();
        validator.validate();
    }
}
```

Spring creates a subclass that overrides the lookup method. Each invocation resolves `paymentValidator` from the container. If it is prototype-scoped, each lookup returns a new instance. **`@Lookup` and constructor injection can coexist**: the repository is injected once, while the validator is retrieved when needed.

- `@Lookup("paymentValidator")` selects a bean by name; without a name, Spring resolves using the return type.
- The abstract method has no source implementation because Spring generates one.
- Lookup methods can accept runtime arguments; the book's no-argument form is not a universal restriction.
- Subclassing requires an overridable method and non-final class.
- Ordinary `@Bean` factory-method-created instances do not support lookup-method overriding in the same way.
- Do not use lookup unnecessarily: returning an existing reference is cheaper than resolving and creating a new bean.

**Remember:** `@Lookup` does not itself guarantee a new object; the target bean's scope determines that.

## 9. `ObjectProvider<T>`: explicit on-demand resolution

`org.springframework.beans.factory.ObjectProvider<T>` is a Spring interface injected into a bean. It lets the bean ask the container for a dependency later.

```java
@Service
class PaymentService {
    private final ObjectProvider<PaymentValidator> provider;

    PaymentService(ObjectProvider<PaymentValidator> provider) {
        this.provider = provider;
    }

    void processPayment() {
        PaymentValidator validator = provider.getObject();
        validator.validate();
    }
}
```

For a prototype validator, two `provider.getObject()` calls create two validator instances. For a singleton validator, they normally return the same instance.

Other methods:

- `getIfAvailable()`: returns `null` if none exists; unresolved ambiguity can still fail.
- `getIfUnique()`: returns `null` when no unique candidate can be selected.
- `stream()`: iterates matching beans.
- `getObject(args)`: can pass explicit constructor/factory arguments when creating a new instance, especially useful for prototypes.

### Payment-specific runtime state

```java
@Component
@Scope("prototype")
class PaymentValidator {
    private final BigDecimal amount;
    PaymentValidator(BigDecimal amount) { this.amount = amount; }
    void validate() { /* use amount */ }
}

// In a singleton service with ObjectProvider<PaymentValidator> provider:
PaymentValidator validator = provider.getObject(new BigDecimal("100"));
```

**Design judgment:** If validation is stateless, prefer one singleton validator with `validate(amount)` rather than creating a prototype per payment. Use `ObjectProvider` when fresh stateful instances are genuinely needed.

## 10. Bean names: `@Component` versus `@Bean`

Default names:

```java
@Component
class PaymentServiceImpl { }
// Bean name: paymentServiceImpl
```

```java
@Configuration
class AppConfig {
    @Bean
    PaymentServiceImpl paymentProcessor() { return new PaymentServiceImpl(); }
}
// Bean name: paymentProcessor
```

For component scanning, Spring normally applies JavaBeans-style decapitalization to the simple class name. For `@Bean`, it normally uses the method name. Explicit names override defaults.

`getBeanDefinitionNames()` includes both application bean definitions and Spring infrastructure definitions such as annotation processors. A `@Configuration` class is itself a Spring-managed component.

A custom `BeanNameGenerator` can be specified through `@ComponentScan(nameGenerator = ...)` for scanned components. Random UUID-based names are possible but usually make production configuration and debugging harder. A configuration class registered directly is not necessarily named by the custom generator configured on its own component scan.

## 11. Two beans of the same type

```java
@Component
class SimpleBean { }

@Configuration
@ComponentScan
class BeanNamingCfg {
    @Bean
    SimpleBean anotherSimpleBean() { return new SimpleBean(); }
}
```

This registers two distinct singleton bean definitions:

- `simpleBean` from `@Component`
- `anotherSimpleBean` from `@Bean`

Both are of type `SimpleBean`, so `ctx.getBean(SimpleBean.class)` throws `NoUniqueBeanDefinitionException` if no unique candidate can be determined. Spring allows multiple beans of one type; the problem is ambiguous **single-bean selection**, not duplicate types.

Retrieve by name:

```java
ctx.getBean("simpleBean", SimpleBean.class);
```

Or get all matching beans:

```java
Map<String, SimpleBean> beans = ctx.getBeansOfType(SimpleBean.class);
beans.forEach((name, bean) -> System.out.println(name));
```

The book's reference to `getBeansOfType(String.class)` in this example is a typo; it should be `SimpleBean.class`.

## 12. Explicit names and aliases

```java
@Component("simpleBeanOne")
class SimpleBean { }
```

```java
@Bean({"simpleBeanThree", "three", "numero_tres"})
SimpleBean simpleBean3() { return new SimpleBean(); }
```

Here `simpleBeanThree` is the primary name, while `three` and `numero_tres` are aliases for **the same bean definition**. They do not create extra definitions. Use `ctx.getAliases("simpleBeanThree")` to inspect aliases.

### IMPORTANT: Aliases versus scope

For a **singleton**:

```java
ctx.getBean("simpleBeanThree") == ctx.getBean("three") // true
```

For a **prototype** bean definition, each separate lookup creates a new instance:

```java
ctx.getBean("simpleBeanThree") == ctx.getBean("three") // false
```

Even repeated lookups using the **same name** create different prototype instances.

**Key distinction:**

- **Bean definition** says how to create the object.
- **Name/alias** identifies that definition.
- **Scope** determines whether lookups reuse an object or create a new one.

## 13. Maven multi-module build lesson

Your learning project uses parent `Spring-6-concepts` with modules `1_SpringBeanCreation` and `1_SpringBeanCreation_boot`. The Boot module depends on the other module. Maven initially failed resolving the parent POM and attempted to access `https://repo.spring.io/libs-snapshot`, receiving HTTP 401.

The build passed when you ran from the root:

```bash
cd Spring-6-concepts
mvn clean install
```

**Correct lesson:** Prefer building from the parent when you need Maven's multi-module reactor to resolve related modules together, but it is not mandatory for every build. To build just the Boot module plus required reactor dependencies:

```bash
mvn -pl 1_SpringBeanCreation_boot -am clean install
```

## Quick revision questions

1. Why does a singleton retain a constructor-injected prototype dependency?
2. How does `@Lookup` obtain a fresh prototype without an implementation in the source class?
3. Why can `ObjectProvider` use constructor injection while still retrieving prototypes on demand?
4. Does `@Lookup` guarantee a new instance when the target is singleton-scoped?
5. What is the default name of `@Component class PaymentServiceImpl`?
6. What is the default name of `@Bean PaymentServiceImpl paymentProcessor()`?
7. Why can `getBean(SimpleBean.class)` fail when two beans have that type?
8. What is the difference between two `@Bean` methods and one `@Bean` method with aliases?
9. If aliases refer to one prototype definition, do two lookups return the same instance?
10. Why is constructor injection generally preferable to field injection?

---
**Core takeaway:** Spring separates bean identity (name and aliases), bean definition (creation instructions), bean scope (instance reuse), and injection/lookup timing (when dependencies are obtained). Understanding those four dimensions explains most of the examples in these chapters.
