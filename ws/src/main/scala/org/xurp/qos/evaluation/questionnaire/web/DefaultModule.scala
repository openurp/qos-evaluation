/*
 * Copyright (C) 2014, The OpenURP Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.xurp.qos.evaluation.questionnaire.web

import org.beangle.commons.cdi.BindModule
import org.xurp.qos.evaluation.questionnaire.service.IndicatorService

/** 问卷域服务模块：旧 Action 绑定已随 web.action 层移除，仅保留服务。 */
class DefaultModule extends BindModule {

  override protected def binding(): Unit = {
    bind(classOf[IndicatorService])
  }

}
