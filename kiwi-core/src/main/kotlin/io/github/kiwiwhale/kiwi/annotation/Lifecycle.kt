package io.github.kiwiwhale.kiwi.annotation

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class OnStart

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class OnStop

/** Receives what is passed to [io.github.kiwiwhale.kiwi.event.EventPublisher.publish], matched by the parameter's type. */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class EventListener
