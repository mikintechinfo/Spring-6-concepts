# Spring Learning Notes — 27 December 2026

These notes capture our discussions from yesterday, using the familiar `PaymentServiceImpl` example.

## 1. Class, object, bean, and thread

- A **class** defines fields and methods; a `.class` file contains bytecode, not an independent executor.
- An **object** is an instance of a class, with its own instance fields.
- A **Spring bean** is an object created or managed by the Spring IoC container.
- A **thread** executes instructions. The JVM loads and executes bytecode through interpretation and JIT-compiled machine code.
- An HTTP request **is not** a thread: in conventional Spring MVC on Tomcat, a pooled worker thread processes a request and can later be reused.

### Our book analogy

One shared book = one singleton `PaymentServiceImpl` object. Three readers = three threads. Each reader's notebook = their own method-local state. Readers can use the same book simultaneously.

```java
@Service
public class PaymentServiceImpl {
    private final AtomicInteger totalPayments = new AtomicInteger();

    public void processPayment(String paymentId) {
        String status = "PROCESSING"; // local to this invocation
        totalPayments.incrementAndGet(); // shared, atomic counter
        status = "DONE";
    }
}
```

Each concurrent call has its own `paymentId` and `status`; all calls access the same singleton object's `totalPayments`. A plain `int` with `++` would have a race condition. Singleton beans typically remain reachable while their application context is alive, but they are not intrinsically immortal.

## 2. Singleton vs prototype

- **Singleton** (Spring default): one bean instance per bean definition per Spring container.
- **Prototype**: Spring creates a new bean instance each time that bean is requested from the container.
- If two singleton controllers each receive a prototype dependency during construction, each normally receives a distinct instance. Subsequent requests to those controllers do **not** automatically refresh the injected prototype.
- `context.getBean(PaymentService.class)` creates a **new** instance for a prototype definition; for a singleton definition it returns the managed shared instance.
- When multiple beans match a requested type, Spring may need `@Primary`, `@Qualifier`, or a bean name to resolve ambiguity.

## 3. Spring beans, Servlets, Tomcat, and Spring MVC

Spring beans are **not built on top of Servlets**. The Spring container can run without a web server.

For a typical Spring Boot MVC request:

1. Tomcat accepts the HTTP request and assigns processing to a worker thread.
2. Tomcat invokes Spring MVC's `DispatcherServlet`.
3. Spring MVC resolves the route and calls the controller.
4. The controller invokes a service bean such as `PaymentServiceImpl`.
5. A response is written back through the Servlet infrastructure.

A **Servlet** is a lower-level HTTP request-handling API. **Spring MVC** builds on the Servlet API, providing controller annotations, argument binding, routing, and response handling. The `DispatcherServlet` is the central Spring MVC servlet.

## 4. Spring Framework vs Spring Boot

- **Spring Framework** supplies the IoC container, dependency injection, AOP, MVC, transaction support, and other foundations.
- **Spring Boot** builds on Spring Framework, simplifying application startup, dependency configuration, auto-configuration, and embedded-server setup.
- Our decision: practise Spring fundamentals inside the existing Spring Boot project while inspecting the underlying Spring behavior. A plain `AnnotationConfigApplicationContext` can help isolate container behavior when useful.

## 5. Inversion of Control (IoC)

IoC means responsibility for assembling dependencies is moved away from the dependent component. Dependency injection is a common implementation of IoC.

Instead of a service constructing its repository:

```java
public PaymentServiceImpl() {
    this.repository = new PaymentRepositoryImpl();
}
```

it accepts a collaborator:

```java
public class PaymentServiceImpl {
    private final PaymentRepository repository;

    public PaymentServiceImpl(PaymentRepository repository) {
        this.repository = repository;
    }
}
```

Spring can create and inject the repository, but the same class can be instantiated manually in a unit test. **DI does not require Spring.**

## 6. Dependency lookup vs dependency injection

**Dependency lookup** means application code actively obtains a dependency from a container:

```java
PaymentService service = context.getBean(PaymentService.class);
```

We distinguished:

- **Dependency pull:** code explicitly gets access to the container and requests a bean.
- **Contextualized dependency lookup:** a component receives a lookup context, for example through `ApplicationContextAware`, then uses that context to retrieve dependencies.
- **Dependency injection:** dependencies are supplied to the component through constructors, setters, or other injection mechanisms.

**Why we preferred DI:** a class that accepts ordinary Java dependencies is easier to test without starting Spring and is less coupled to Spring APIs. Lookup remains useful in selected dynamic-resolution scenarios.

## 7. Constructor and setter injection

**Constructor injection** is usually best for required dependencies:

```java
@Service
public class PaymentServiceImpl {
    private final PaymentRepository repository;

    public PaymentServiceImpl(PaymentRepository repository) {
        this.repository = repository;
    }
}
```

- It makes required dependencies explicit.
- It permits immutable `final` fields.
- It allows plain Java unit tests with fake or mocked repositories.

**Setter injection** can suit optional or reconfigurable dependencies, though optional constructor parameters and configuration-based bean creation are often clearer. Both styles can coexist in a class. If a bean is unconditionally component-scanned, Spring normally attempts to create it; a property such as `payment.notification.enabled` does not control creation unless configuration explicitly uses it, for example with `@ConditionalOnProperty`.

## 8. Lombok and `@RequiredArgsConstructor`

Lombok generates boilerplate at compile time. `@RequiredArgsConstructor` generates constructor parameters for uninitialized `final` fields and fields marked `@NonNull` that need initialization.

```java
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl {
    private final PaymentRepository repository;
}
```

This is effectively equivalent to writing a constructor that accepts `PaymentRepository`. Lombok does **not** create the repository bean; Spring resolves and injects it. A `final` field must be assigned during declaration or construction, and cannot be reassigned afterward.

## 9. Unit tests vs integration tests

A unit test can instantiate the service without starting Spring:

```java
PaymentRepository fakeRepository = new InMemoryPaymentRepository();
PaymentServiceImpl service = new PaymentServiceImpl(fakeRepository);
```

An integration test may start a Spring application context to verify wiring, configuration, persistence, or HTTP behavior. This distinction was one of our important takeaways.

## 10. GitLab and Bitbucket (brief side discussion)

Both host Git repositories and support collaboration and CI/CD. Bitbucket fits Atlassian-centric workflows; GitLab offers an integrated DevSecOps platform. We also discussed using Git hosting for the Spring learning repository.

## Key takeaways

1. **Threads execute methods; objects do not execute themselves.**
2. **One singleton object can serve multiple concurrent threads.**
3. **A request is processed by a thread; it is not itself a thread.**
4. **Spring beans and Servlets are different abstractions.**
5. **Spring MVC uses the Servlet API; Spring Boot simplifies Spring application setup.**
6. **Prototype lookup produces a new instance, but injecting a prototype once into a singleton does not create one per request.**
7. **Prefer constructor DI for required dependencies and easy unit testing.**
8. **Lombok generates constructors; Spring injects beans.**

## Suggested next experiment

In your existing Spring Boot project, create a singleton service with a method-local variable and an `AtomicInteger` field, call it concurrently through a controller, and observe the separate request values versus the shared counter. Then write a plain JUnit test that constructs the service without a Spring context.
