package dev.zprestige.prestige.client.event;

import java.util.Arrays;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EventBus {
   private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

   public void registerListener(Object object) {
      this.listeners(object);
   }

   public void unregisterListener(Object object) {
      this.listeners.removeIf(listener -> listener.getObject().equals(object));
   }

   private void listeners(Object object) {
      Class<?> c = object.getClass();
      Arrays.stream(c.getDeclaredMethods())
         .forEach(
            method -> {
               if (method.isAnnotationPresent(EventListener.class)) {
                  Class<?>[] parameterTypes = method.getParameterTypes();
                  this.listeners
                     .add(
                        new Listener(method, object, parameterTypes[0], ((EventListener)method.getAnnotation(EventListener.class)).getPriority().getPriority())
                     );
               }
            }
         );
   }

   public boolean invoke(Event event) {
      new CopyOnWriteArrayList<>(this.listeners).stream().filter(listener -> listener.getEvent().equals(event.getClass())).forEach(listener -> {
         try {
            listener.getMethod().invoke(listener.getObject(), event);
         } catch (Exception exception) {
            exception.printStackTrace();
         }
      });
      return event.isCancelled();
   }
}
