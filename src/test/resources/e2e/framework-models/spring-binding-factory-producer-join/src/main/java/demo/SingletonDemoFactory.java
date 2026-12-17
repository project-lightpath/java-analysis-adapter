package demo;

import org.springframework.beans.factory.FactoryBean;

public class SingletonDemoFactory implements FactoryBean<Widget> {

  @Override
  public Widget getObject() {
    return new Widget();
  }

  @Override
  public Class<?> getObjectType() {
    return Widget.class;
  }

  @Override
  public boolean isSingleton() {
    return true;
  }
}
