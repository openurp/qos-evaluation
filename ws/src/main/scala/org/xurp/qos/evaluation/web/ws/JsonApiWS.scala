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

package org.xurp.qos.evaluation.web.ws

import org.beangle.commons.collection.Collections
import org.beangle.commons.collection.page.Page
import org.beangle.commons.lang.Strings
import org.beangle.commons.json.{Json, JsonArray, JsonObject}
import org.beangle.data.dao.EntityDao
import org.beangle.data.json.JsonAPI
import org.beangle.data.model.Entity
import org.beangle.data.model.meta.EntityType
import org.beangle.data.model.pojo.Updatable
import org.beangle.she.webmvc.{EntityAction, PopulateHelper, QueryHelper}
import org.beangle.webmvc.annotation.{mapping, param, response}
import org.beangle.webmvc.context.{ActionContext, Params}
import org.beangle.webmvc.support.{ActionSupport, MimeSupport}

import java.time.Instant
import scala.compiletime.uninitialized

/** 评教 WS 基类：JSON:API 读写骨架（仿 xurp/edu/exam）。 */
abstract class JsonApiWS[T <: Entity[?]] extends ActionSupport, EntityAction[T], MimeSupport {
  var entityDao: EntityDao = uninitialized

  @response
  def search(): Json = {
    val datas = entityDao.search(getQueryBuilder)
    val limit = QueryHelper.pageLimit

    given ctx: JsonAPI.Context = buildJsonApiContext()

    val rs = JsonAPI.newJson(datas.map(t => JsonAPI.create(t, "")))
    datas match {
      case p: Page[?] =>
        val meta = new JsonObject()
        val page = new JsonObject()
        rs.add("meta", meta)
        meta.add("page", page)
        page.add("number", p.pageIndex)
        page.add("size", limit.pageSize)
        page.add("total", p.totalItems)
      case _ =>
    }
    rs
  }

  @mapping(value = "{id}", methods = "patch")
  def update(@param("id") id: String): JsonObject = {
    val entity = PopulateHelper.populate(getModel(id), entityDao.domain.getEntity(entityClass).get, simpleEntityName)
    persist(entity)
  }

  @mapping(methods = "post")
  def save(): JsonObject = {
    persist(populateEntity())
  }

  private def persist(entity: T): JsonObject = {
    entity match {
      case updated: Updatable => updated.updatedAt = Instant.now
      case _ =>
    }
    saveOrUpdate(entity)
    message("保存成功")
  }

  /** 删除 id：兼容 ?id=1 / ?ids=1,2 与框架惯用的 {simpleEntityName}.id / {simpleEntityName}Ids。 */
  protected def getRemoveIds(): List[String] = {
    val direct = getAll("id").toList.map(_.toString) ++
      getAll("ids").toList.flatMap(v => Strings.split(v.toString, ",").toList)
    val ids = direct.map(_.trim).filter(_.nonEmpty)
    if (ids.nonEmpty) ids else getIds(simpleEntityName)
  }

  protected def message(msg: String): JsonObject = {
    val r = new JsonObject()
    val meta = new JsonObject()
    r.add("meta", meta)
    meta.add("message", msg)
    r
  }

  protected def configJsonApi(ctx: JsonAPI.Context): Unit

  @response
  @mapping("{id}")
  def info(id: String): JsonObject = {
    given ctx: JsonAPI.Context = buildJsonApiContext()

    val model = getModel(id)
    if (null == model) {
      val r = new JsonObject()
      val errors = new JsonArray()
      val e = new JsonObject()
      e.add("status", "404")
      e.add("title", "记录不存在")
      errors.add(e)
      r.add("errors", errors)
      return r
    }
    val resources = Collections.newBuffer[JsonAPI.Resource]
    resources.addOne(toResource(model))
    resources.addAll(loadExtr(model))
    configJsonApi(ctx)
    JsonAPI.newJson(resources)
  }

  protected def convertId2(entityType: EntityType, id: String): Any = {
    Params.converter.convert(id, entityType.id.clazz) match {
      case None => null
      case Some(nid) => nid
    }
  }

  @response
  def remove(): JsonObject = {
    val et = entityDao.domain.getEntity(entityClass).get
    val models = getModels[T](et, getRemoveIds().map(x => convertId2(et, x)))
    remove(models)
    val r = new JsonObject()
    val meta = new JsonObject()
    r.add("meta", meta)
    meta.add("message", "取消成功")
    r
  }

  protected def buildJsonApiContext(): JsonAPI.Context = {
    val ctx = JsonAPI.context(ActionContext.current.params)
    configJsonApi(ctx)
    ctx
  }

  protected def saveOrUpdate(entity: T): Unit = {
    entityDao.saveOrUpdate(entity)
  }

  protected def remove(entities: Iterable[T]): Unit = {
    entityDao.remove(entities)
  }

  protected def loadExtr(entity: T)(using context: JsonAPI.Context): Iterable[JsonAPI.Resource] = {
    List.empty
  }

  protected def toResource(entity: T)(using context: JsonAPI.Context): JsonAPI.Resource = {
    JsonAPI.create(entity, "")
  }

  protected def toResources(entities: Iterable[T])(using context: JsonAPI.Context): Iterable[JsonAPI.Resource] = {
    entities.map(r => JsonAPI.create(r, ""))
  }

  protected def toJson(entity: T): JsonObject = {
    given ctx: JsonAPI.Context = buildJsonApiContext()

    JsonAPI.newJson(toResource(entity))
  }

  protected def toJson(entities: Iterable[T]): JsonObject = {
    given ctx: JsonAPI.Context = buildJsonApiContext()

    JsonAPI.newJson(toResources(entities))
  }
}
